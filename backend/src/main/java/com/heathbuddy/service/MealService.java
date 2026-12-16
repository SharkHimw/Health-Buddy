package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.MealRecord;
import com.heathbuddy.repository.MealRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 校验饮食记录，并保证同一条记录重复提交时只保存一次。 */
@Service
public class MealService {
    private final MealRepository mealRepository;

    public MealService(MealRepository mealRepository) {
        this.mealRepository = mealRepository;
    }

    public List<MealRecord> findAll(String userId) {
        return mealRepository.findAll(userId);
    }

    @Transactional
    public MealRecord save(String userId, MealRecord meal, boolean importing) {
        validate(meal, importing);
        mealRepository.insert(userId, meal);
        return mealRepository.findById(userId, meal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.GONE, "这条饮食记录已删除"));
    }

    public void delete(String userId, String id) {
        validateId(id);
        mealRepository.delete(userId, id);
    }

    private static void validate(MealRecord meal, boolean importing) {
        validateId(meal.id());
        if (meal.at() == null || meal.items() == null || meal.items().isEmpty() || meal.items().size() > 100 ||
                meal.items().stream().anyMatch(item -> item == null || item.name() == null ||
                        item.name().isBlank() || item.name().length() > 160 ||
                        item.portion() == null || item.portion().length() > 160)) {
            throw new IllegalArgumentException("请确认用餐时间、食物和份量");
        }
        if (meal.estimatedCalories() != null && (!Double.isFinite(meal.estimatedCalories()) || meal.estimatedCalories() < 0)) {
            throw new IllegalArgumentException("估算热量必须为非负数字");
        }
        boolean storedDemo = importing && "演示识别".equals(meal.source());
        if (!storedDemo && !"手动记录".equals(meal.source()) && !"AI 识别".equals(meal.source())) {
            throw new IllegalArgumentException("饮食记录缺少有效的识别来源");
        }
    }

    private static void validateId(String id) {
        if (id == null || id.isBlank() || id.length() > 200) {
            throw new IllegalArgumentException("记录编号不正确");
        }
    }
}
