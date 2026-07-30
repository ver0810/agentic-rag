#!/usr/bin/env bash
set -e

cd /workspaces/agentic-rag

echo "[post-create] Making Maven wrapper executable ..."
chmod +x mvnw

echo "[post-create] Checking tooling versions ..."
java -version
./mvnw -version || true
node -v
npm -v
python3 --version

echo "[post-create] Installing frontend dependencies ..."
cd frontend
npm install

echo "[post-create] Installing Python doc-parser dependencies ..."
cd /workspaces/agentic-rag/doc-parser-service
python3 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"

cd /workspaces/agentic-rag
echo "[post-create] Done. Copy .env.example to .env and fill in your AI API keys to run the app."


# 关键：每次容器创建后自动修正权限
sudo chown -R $(id -u):$(id -g) /home/vscode/.local/share/opencode /home/vscode/.config/opencode