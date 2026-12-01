package com.example.javakur.service;

import com.example.javakur.model.FoodOrder;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class OrderPriceCalculator {
    private static final int MONEY_SCALE = 2;

    private OrderPriceCalculator() {
    }

    static void applyPrices(FoodOrder order) {
        BigDecimal subtotal = order.getItems().stream()
                .map(item -> item.getPriceAtPurchase()
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal multiplier = order.getPriceMultiplier() == null
                ? BigDecimal.ONE : order.getPriceMultiplier();
        order.setSubtotal(subtotal);
        order.setTotalPrice(subtotal.multiply(multiplier)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP));
    }
}