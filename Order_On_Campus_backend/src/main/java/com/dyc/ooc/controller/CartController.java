package com.dyc.ooc.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dyc.ooc.domain.pojo.TCart;
import com.dyc.ooc.domain.pojo.TDish;
import com.dyc.ooc.domain.pojo.TWindow;
import com.dyc.ooc.domain.vo.CartVO;
import com.dyc.ooc.service.TCartService;
import com.dyc.ooc.service.TDishService;
import com.dyc.ooc.service.TWindowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "购物车管理", description = "购物车增删改查")
public class CartController {

    @Autowired
    private TCartService cartService;

    @Autowired
    private TDishService dishService;

    @Autowired
    private TWindowService windowService;

    /**
     * 6.1 查看购物车
     */
    @GetMapping
    @Operation(summary = "查看购物车", description = "获取当前用户的购物车内容")
    public SaResult list() {
        Long userId = StpUtil.getLoginIdAsLong();
        LambdaQueryWrapper<TCart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCart::getUserId, userId);
        wrapper.orderByDesc(TCart::getCreateTime);
        List<TCart> carts = cartService.list(wrapper);

        // 收集 dishId 和 windowId
        Set<Long> dishIds = carts.stream().map(TCart::getDishId).collect(Collectors.toSet());
        Set<Long> windowIds = carts.stream().map(TCart::getWindowId).collect(Collectors.toSet());

        Map<Long, TDish> dishMap = new HashMap<>();
        if (!dishIds.isEmpty()) {
            List<TDish> dishes = dishService.listByIds(dishIds);
            for (TDish d : dishes) dishMap.put(d.getId(), d);
        }

        Map<Long, String> windowNameMap = new HashMap<>();
        if (!windowIds.isEmpty()) {
            List<TWindow> windows = windowService.listByIds(windowIds);
            for (TWindow w : windows) windowNameMap.put(w.getId(), w.getName());
        }

        BigDecimal total = BigDecimal.ZERO;
        List<CartVO.CartItem> items = new ArrayList<>();
        for (TCart c : carts) {
            TDish dish = dishMap.get(c.getDishId());
            if (dish == null || dish.getStatus() != 1) continue; // 下架菜品跳过

            CartVO.CartItem item = new CartVO.CartItem();
            item.setId(c.getId());
            item.setDishId(c.getDishId());
            item.setDishName(dish.getName());
            item.setDishImage(dish.getImage());
            item.setDishPrice(dish.getPrice());
            item.setWindowId(c.getWindowId());
            item.setWindowName(windowNameMap.getOrDefault(c.getWindowId(), ""));
            item.setQuantity(c.getQuantity());
            BigDecimal subtotal = dish.getPrice().multiply(BigDecimal.valueOf(c.getQuantity()));
            item.setSubtotal(subtotal);
            items.add(item);
            total = total.add(subtotal);
        }

        CartVO vo = new CartVO();
        vo.setItems(items);
        vo.setTotalAmount(total);
        vo.setItemCount(items.size());
        return SaResult.data(vo);
    }

    /**
     * 6.2 添加到购物车
     */
    @PostMapping
    @Operation(summary = "添加到购物车", description = "将菜品加入购物车，已存在则增加数量")
    public SaResult add(@RequestBody Map<String, Object> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        Long dishId = Long.valueOf(body.get("dishId").toString());
        Integer quantity = body.get("quantity") != null ? (Integer) body.get("quantity") : 1;

        TDish dish = dishService.getById(dishId);
        if (dish == null || dish.getStatus() != 1) {
            return SaResult.error("菜品不存在或已下架");
        }

        // 已存在则累加数量
        LambdaQueryWrapper<TCart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCart::getUserId, userId).eq(TCart::getDishId, dishId);
        TCart exist = cartService.getOne(wrapper);
        if (exist != null) {
            exist.setQuantity(exist.getQuantity() + quantity);
            cartService.updateById(exist);
        } else {
            TCart cart = new TCart();
            cart.setUserId(userId);
            cart.setDishId(dishId);
            cart.setWindowId(dish.getWindowId());
            cart.setQuantity(quantity);
            cart.setCreateTime(new Date());
            cartService.save(cart);
        }
        return SaResult.ok("已添加到购物车");
    }

    /**
     * 6.3 更新数量
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新购物车项", description = "修改购物车中菜品数量")
    public SaResult update(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Integer quantity = body.get("quantity");
        if (quantity == null || quantity <= 0) {
            return SaResult.error("数量必须大于0");
        }
        TCart cart = cartService.getById(id);
        if (cart == null) {
            return SaResult.error("购物车项不存在");
        }
        cart.setQuantity(quantity);
        cartService.updateById(cart);
        return SaResult.ok("已更新");
    }

    /**
     * 6.4 删除购物车项
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除购物车项", description = "从购物车移除指定项")
    public SaResult remove(@PathVariable Long id) {
        cartService.removeById(id);
        return SaResult.ok("已移除");
    }

    /**
     * 6.5 清空购物车
     */
    @DeleteMapping
    @Operation(summary = "清空购物车", description = "清空当前用户的全部购物车")
    public SaResult clear() {
        Long userId = StpUtil.getLoginIdAsLong();
        LambdaQueryWrapper<TCart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCart::getUserId, userId);
        cartService.remove(wrapper);
        return SaResult.ok("购物车已清空");
    }

    /**
     * 6.6 批量删除购物车项
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除购物车项", description = "批量移除指定的购物车项")
    public SaResult batchRemove(@RequestBody Map<String, List<Long>> body) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<Long> ids = body.get("ids");
        if (ids == null || ids.isEmpty()) {
            return SaResult.error("请选择要删除的项");
        }
        LambdaQueryWrapper<TCart> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TCart::getUserId, userId).in(TCart::getId, ids);
        cartService.remove(wrapper);
        return SaResult.ok();
    }
}
