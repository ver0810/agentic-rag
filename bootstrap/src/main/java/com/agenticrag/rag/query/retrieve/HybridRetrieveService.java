package com.agenticrag.rag.query.retrieve;

import com.agenticrag.infra.ai.config.RagProperties;
import com.agenticrag.infra.ai.port.embedding.KnowledgeEmbeddingPort;
import com.agenticrag.infra.ai.port.vector.VectorIndexPort;
import com.agenticrag.infra.ai.observability.TokenCostEstimator;
import com.agenticrag.rag.query.RagCacheService;
import com.agenticrag.rag.query.RagTraceRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * 混合检索服务实现：对每个查询执行向量+关键词检索，并按 RRF 算法合并多查询结果。
 */
@Slf4j
@Service
public class HybridRetrieveService implements RetrieveService {

    private final KnowledgeEmbeddingPort embeddingPort;
    private final VectorIndexPort vectorIndexPort;
    private final RagProperties ragProperties;
    private final RagTraceRecorder ragTraceRecorder;
    private final TokenCostEstimator tokenCostEstimator;
    private final RagCacheService ragCacheService;
    private final Executor applicationTaskExecutor;

    public HybridRetrieveService(KnowledgeEmbeddingPort embeddingPort,
                                 VectorIndexPort vectorIndexPort,
                                 RagProperties ragProperties,
                                 RagTraceRecorder ragTraceRecorder,
                                 TokenCostEstimator tokenCostEstimator,
                                 RagCacheService ragCacheService,
                                 Executor applicationTaskExecutor) {
        this.embeddingPort = embeddingPort;
        this.vectorIndexPort = vectorIndexPort;
        this.ragProperties = ragProperties;
        this.ragTraceRecorder = ragTraceRecorder;
        this.tokenCostEstimator = tokenCostEstimator;
        this.ragCacheService = ragCacheService;
        this.applicationTaskExecutor = applicationTaskExecutor;
    }

    @Override
    public RetrieveResult retrieve(List<String> queries, String kbId, int topK, double threshold, String traceId) {
        String retrieveNodeId = ragTraceRecorder.startNode(traceId, "retrieve", "hybrid_retrieve",
                Map.of("queries", queries, "kbId", kbId));
        try {
            Map<String, Object> filter = Map.of("kbId", kbId);
            List<List<? extends VectorIndexPort.SearchResult>> allVectorResults = new ArrayList<>();
            List<List<? extends VectorIndexPort.SearchResult>> allKeywordResults = new ArrayList<>();
            int totalEstimatedEmbeddingTokens = 0;
            double totalEstimatedEmbeddingCost = 0;

            if (ragProperties.isParallelRetrievalEnabled() && queries.size() > 1) {
                List<CompletableFuture<QueryResultPair>> futures = queries.stream()
                        .map(q -> CompletableFuture.supplyAsync(() -> performSingleRetrieve(q, topK, threshold, filter), applicationTaskExecutor))
                        .toList();

                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

                for (CompletableFuture<QueryResultPair> future : futures) {
                    QueryResultPair pair = future.join();
                    allVectorResults.add(pair.vectorResults());
                    if (pair.keywordResults() != null) {
                        allKeywordResults.add(pair.keywordResults());
                    }
                    totalEstimatedEmbeddingTokens += pair.tokens();
                    totalEstimatedEmbeddingCost += pair.cost();
                }
            } else {
                for (String q : queries) {
                    QueryResultPair pair = performSingleRetrieve(q, topK, threshold, filter);
                    allVectorResults.add(pair.vectorResults());
                    if (pair.keywordResults() != null) {
                        allKeywordResults.add(pair.keywordResults());
                    }
                    totalEstimatedEmbeddingTokens += pair.tokens();
                    totalEstimatedEmbeddingCost += pair.cost();
                }
            }

            List<? extends VectorIndexPort.SearchResult> results = queries.size() == 1
                    ? allVectorResults.get(0)
                    : mergeMultiQueryResults(allVectorResults, allKeywordResults, topK);

            ragTraceRecorder.completeNode(traceId, retrieveNodeId, Map.of("resultCount", results.size()));
            return new RetrieveResult(results, totalEstimatedEmbeddingTokens, totalEstimatedEmbeddingCost);
        } catch (Exception ex) {
            ragTraceRecorder.failNode(traceId, retrieveNodeId, ex.getMessage(), Map.of());
            throw ex;
        }
    }

    private QueryResultPair performSingleRetrieve(String q, int effectiveTopK, double effectiveThreshold, Map<String, Object> filter) {
        int estimatedTokens = tokenCostEstimator.estimateTokens(q);
        double estimatedCost = tokenCostEstimator.estimateEmbeddingCost(estimatedTokens);

        float[] queryEmbedding = ragCacheService.getEmbedding(q);
        if (queryEmbedding == null) {
            queryEmbedding = embeddingPort.embed(q);
            ragCacheService.putEmbedding(q, queryEmbedding);
        }

        List<? extends VectorIndexPort.SearchResult> vectorResults = vectorIndexPort.search(queryEmbedding, effectiveTopK, filter)
                .stream().filter(r -> r.score() >= effectiveThreshold).toList();

        List<? extends VectorIndexPort.SearchResult> keywordResults = null;
        if (ragProperties.isHybridEnabled()) {
            keywordResults = vectorIndexPort.keywordSearch(q, effectiveTopK, filter)
                    .stream().filter(r -> r.score() >= effectiveThreshold).toList();
        }

        return new QueryResultPair(vectorResults, keywordResults, estimatedTokens, estimatedCost);
    }

    private List<? extends VectorIndexPort.SearchResult> mergeMultiQueryResults(
            List<List<? extends VectorIndexPort.SearchResult>> allVectorResults,
            List<List<? extends VectorIndexPort.SearchResult>> allKeywordResults,
            int topK) {
        int k = ragProperties.getRrfK();
        Map<String, Double> rrfScores = new LinkedHashMap<>();
        Map<String, VectorIndexPort.SearchResult> resultLookup = new LinkedHashMap<>();

        for (List<? extends VectorIndexPort.SearchResult> vectorResults : allVectorResults) {
            for (int i = 0; i < vectorResults.size(); i++) {
                VectorIndexPort.SearchResult result = vectorResults.get(i);
                double rrfScore = 1.0 / (k + i + 1);
                rrfScores.merge(result.chunkId(), rrfScore, Double::sum);
                resultLookup.putIfAbsent(result.chunkId(), result);
            }
        }

        for (List<? extends VectorIndexPort.SearchResult> keywordResults : allKeywordResults) {
            for (int i = 0; i < keywordResults.size(); i++) {
                VectorIndexPort.SearchResult result = keywordResults.get(i);
                double rrfScore = 1.0 / (k + i + 1);
                rrfScores.merge(result.chunkId(), rrfScore, Double::sum);
                resultLookup.putIfAbsent(result.chunkId(), result);
            }
        }

        return rrfScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(topK)
                .map(entry -> {
                    VectorIndexPort.SearchResult source = resultLookup.get(entry.getKey());
                    return new SearchResultView(source.chunkId(), source.content(), entry.getValue().floatValue(), source.metadata());
                })
                .toList();
    }

    private record QueryResultPair(
            List<? extends VectorIndexPort.SearchResult> vectorResults,
            List<? extends VectorIndexPort.SearchResult> keywordResults,
            int tokens,
            double cost
    ) {}

    private record SearchResultView(String chunkId, String content, float score, Map<String, Object> metadata)
            implements VectorIndexPort.SearchResult {}
}
