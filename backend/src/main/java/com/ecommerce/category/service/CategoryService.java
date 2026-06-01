package com.ecommerce.category.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.category.dto.CategoryRequest;
import com.ecommerce.category.dto.CategoryTreeResponse;
import com.ecommerce.category.entity.Category;
import com.ecommerce.category.mapper.CategoryMapper;
import com.ecommerce.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;

    public List<CategoryTreeResponse> getTree() {
        List<Category> all = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .eq(Category::getStatus, 1)
                        .orderByAsc(Category::getSort)
                        .orderByAsc(Category::getId)
        );
        List<CategoryTreeResponse> nodes = all.stream()
                .map(c -> new CategoryTreeResponse(c.getId(), c.getParentId(), c.getName(), c.getIcon(), c.getSort()))
                .toList();
        Map<Long, List<CategoryTreeResponse>> grouped = nodes.stream()
                .collect(Collectors.groupingBy(CategoryTreeResponse::getParentId));
        List<CategoryTreeResponse> tree = new ArrayList<>();
        for (CategoryTreeResponse node : nodes) {
            if (node.getParentId() == 0L) {
                buildChildren(node, grouped);
                tree.add(node);
            }
        }
        return tree;
    }

    private void buildChildren(CategoryTreeResponse node, Map<Long, List<CategoryTreeResponse>> grouped) {
        List<CategoryTreeResponse> children = grouped.get(node.getId());
        if (children != null && !children.isEmpty()) {
            for (CategoryTreeResponse child : children) {
                buildChildren(child, grouped);
            }
            node.setChildren(children);
        }
    }

    public List<Category> listAll() {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<Category>()
                        .orderByAsc(Category::getSort)
                        .orderByAsc(Category::getId)
        );
    }

    public Category getById(Long id) {
        Category c = categoryMapper.selectById(id);
        if (c == null) throw new BizException(404, "分类不存在");
        return c;
    }

    public void create(CategoryRequest req) {
        Category c = new Category();
        c.setParentId(req.getParentId());
        c.setName(req.getName());
        c.setIcon(req.getIcon());
        c.setSort(req.getSort() != null ? req.getSort() : 0);
        c.setStatus(1);
        categoryMapper.insert(c);
    }

    public void update(Long id, CategoryRequest req) {
        Category c = getById(id);
        c.setParentId(req.getParentId());
        c.setName(req.getName());
        c.setIcon(req.getIcon());
        if (req.getSort() != null) c.setSort(req.getSort());
        categoryMapper.updateById(c);
    }

    public void delete(Long id) {
        Category c = getById(id);
        Long childCount = categoryMapper.selectCount(
                new LambdaQueryWrapper<Category>().eq(Category::getParentId, id)
        );
        if (childCount > 0) throw new BizException(400, "该分类下有子分类，无法删除");
        categoryMapper.deleteById(id);
    }

    public void updateStatus(Long id, Integer status) {
        Category c = getById(id);
        c.setStatus(status);
        categoryMapper.updateById(c);
    }
}
