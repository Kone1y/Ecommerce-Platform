package com.ecommerce.category.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CategoryServiceTest {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryMapper categoryMapper;

    private static final String TEST_PREFIX = "test_cat_";

    @AfterEach
    void cleanup() {
        List<Category> cats = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>().likeRight(Category::getName, TEST_PREFIX)
        );
        for (Category cat : cats) {
            categoryMapper.delete(new LambdaQueryWrapper<Category>().eq(Category::getParentId, cat.getId()));
            categoryMapper.deleteById(cat.getId());
        }
    }

    @Test
    void testGetTree() {
        CategoryRequest parent = new CategoryRequest();
        parent.setParentId(1L);
        parent.setName(TEST_PREFIX + "电子产品");
        parent.setSort(99);
        categoryService.create(parent);

        List<CategoryTreeResponse> tree = categoryService.getTree();
        assertNotNull(tree);
        assertTrue(tree.size() > 0);
    }

    @Test
    void testCreateCategory() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "食品");
        request.setSort(50);
        categoryService.create(request);

        List<Category> all = categoryService.listAll();
        assertTrue(all.stream().anyMatch(c -> c.getName().equals(TEST_PREFIX + "食品")));
    }

    @Test
    void testUpdateCategory() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "服装");
        categoryService.create(request);

        Category created = categoryMapper.selectOne(
                new LambdaQueryWrapper<Category>().eq(Category::getName, TEST_PREFIX + "服装")
        );
        assertNotNull(created);

        CategoryRequest update = new CategoryRequest();
        update.setParentId(0L);
        update.setName(TEST_PREFIX + "服饰");
        categoryService.update(created.getId(), update);

        Category updated = categoryMapper.selectById(created.getId());
        assertEquals(TEST_PREFIX + "服饰", updated.getName());
    }

    @Test
    void testDeleteCategoryWithoutChildren() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "临时分类");
        categoryService.create(request);

        Category created = categoryMapper.selectOne(
                new LambdaQueryWrapper<Category>().eq(Category::getName, TEST_PREFIX + "临时分类")
        );
        assertNotNull(created);

        categoryService.delete(created.getId());
        assertNull(categoryMapper.selectById(created.getId()));
    }

    @Test
    void testDeleteCategoryWithChildrenFails() {
        CategoryRequest parent = new CategoryRequest();
        parent.setParentId(0L);
        parent.setName(TEST_PREFIX + "父分类");
        categoryService.create(parent);

        Category created = categoryMapper.selectOne(
                new LambdaQueryWrapper<Category>().eq(Category::getName, TEST_PREFIX + "父分类")
        );
        assertNotNull(created);

        CategoryRequest child = new CategoryRequest();
        child.setParentId(created.getId());
        child.setName(TEST_PREFIX + "子分类");
        categoryService.create(child);

        BizException ex = assertThrows(BizException.class, () -> categoryService.delete(created.getId()));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("子分类"));
    }

    @Test
    void testUpdateStatus() {
        CategoryRequest request = new CategoryRequest();
        request.setParentId(0L);
        request.setName(TEST_PREFIX + "状态测试");
        categoryService.create(request);

        Category created = categoryMapper.selectOne(
                new LambdaQueryWrapper<Category>().eq(Category::getName, TEST_PREFIX + "状态测试")
        );
        assertNotNull(created);

        categoryService.updateStatus(created.getId(), 0);
        assertEquals(0, categoryMapper.selectById(created.getId()).getStatus());

        categoryService.updateStatus(created.getId(), 1);
        assertEquals(1, categoryMapper.selectById(created.getId()).getStatus());
    }
}
