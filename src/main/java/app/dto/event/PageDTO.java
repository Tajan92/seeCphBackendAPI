package app.dto.event;

import java.util.List;

public record PageDTO<T>(
        List<T> content,
        int page,
        int pageSize,
        long totalElements,
        int totalPages
) {
    public static <T> PageDTO<T> of(List<T> content, int page, int pageSize, long totalElements) {
        int totalPages = (int) Math.ceil((double) totalElements / pageSize);
        return new PageDTO<>(content, page, pageSize, totalElements, totalPages);
    }
}