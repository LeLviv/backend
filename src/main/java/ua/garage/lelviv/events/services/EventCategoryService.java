package ua.garage.lelviv.events.services;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.garage.lelviv.events.entities.EventCategory;
import ua.garage.lelviv.events.entities.EventCategoryRepository;
import ua.garage.lelviv.events.exception.BadEventRequestException;

@Service
@RequiredArgsConstructor
public class EventCategoryService {

    private final EventCategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<String> getAllowedCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(EventCategory::getName)
                .toList();
    }

    @Transactional
    public String addCategory(String name) {
        String normalized = normalize(name);
        if (categoryRepository.existsByNameIgnoreCase(normalized)) {
            throw new BadEventRequestException("Category already exists: " + normalized);
        }
        return categoryRepository
                .save(EventCategory.builder().name(normalized).build())
                .getName();
    }

    @Transactional
    public void removeCategory(String name) {
        String normalized = normalize(name);
        EventCategory category = categoryRepository
                .findByNameIgnoreCase(normalized)
                .orElseThrow(() -> new BadEventRequestException("Category not found: " + normalized));
        categoryRepository.delete(category);
    }

    @Transactional(readOnly = true)
    public void validateCategory(String category) {
        if (category == null || category.isBlank()) {
            return;
        }
        String normalized = category.strip();
        if (!categoryRepository.existsByNameIgnoreCase(normalized)) {
            throw new BadEventRequestException("Invalid event category: " + normalized);
        }
    }

    private static String normalize(String name) {
        if (name == null || name.isBlank()) {
            throw new BadEventRequestException("Category name cannot be blank");
        }
        return name.strip();
    }
}
