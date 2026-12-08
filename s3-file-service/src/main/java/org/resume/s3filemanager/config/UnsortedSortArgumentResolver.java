package org.resume.s3filemanager.config;

import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Игнорирует сортировку из запроса, оставляя порядок выдачи серверу.
 */
public class UnsortedSortArgumentResolver extends SortHandlerMethodArgumentResolver {

    /**
     * Возвращает несортированный порядок независимо от параметров запроса.
     */
    @Override
    public Sort resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        return Sort.unsorted();
    }
}
