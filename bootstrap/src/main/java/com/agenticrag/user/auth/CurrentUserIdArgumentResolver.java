package com.agenticrag.user.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * 当前用户 ID 参数解析器，从请求属性中提取已认证用户信息注入到控制器方法参数。
 */
@Component
public class CurrentUserIdArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && (String.class.equals(parameter.getParameterType())
                || AuthenticatedUser.class.equals(parameter.getParameterType()));
    }

    @Override
    public Object resolveArgument(MethodParameter parameter,
                                  ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest,
                                  WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            return null;
        }
        AuthenticatedUser currentUser = (AuthenticatedUser) request.getAttribute(AuthConstants.CURRENT_USER);
        if (currentUser == null) {
            return null;
        }
        if (String.class.equals(parameter.getParameterType())) {
            return currentUser.getUserId();
        }
        return currentUser;
    }
}
