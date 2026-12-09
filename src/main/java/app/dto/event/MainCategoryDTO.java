package app.dto.event;

import app.enums.MainCategory;

public record MainCategoryDTO(String key, String label) {
    public static MainCategoryDTO from(MainCategory main) {
        return new MainCategoryDTO(main.name(), main.getLabel());
    }
}