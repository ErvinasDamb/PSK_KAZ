package com.example.javakur.service;

import com.example.javakur.exception.ValidationException;
import com.example.javakur.model.Client;
import com.example.javakur.model.FoodOrder;
import com.example.javakur.model.OrderStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Bendras užsakymų filtras; null reikšmė reiškia, kad pagal tą lauką nefiltruojama. */
record OrderFilter(OrderStatus status, Long restaurantId, LocalDate fromDate,
                   LocalDate toDate, String clientQuery) {

    OrderFilter {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ValidationException("Datos nuo negali būti vėlesnė už datą iki");
        }
        clientQuery = clientQuery == null ? "" : clientQuery.trim().toLowerCase(Locale.ROOT);
    }

    List<FoodOrder> apply(List<FoodOrder> orders) {
        return orders.stream()
                .filter(this::matchesStatus)
                .filter(this::matchesRestaurant)
                .filter(this::matchesFromDate)
                .filter(this::matchesToDate)
                .filter(this::matchesClient)
                .toList();
    }

    private boolean matchesStatus(FoodOrder order) {
        return status == null || order.getStatus() == status;
    }

    private boolean matchesRestaurant(FoodOrder order) {
        return restaurantId == null || order.getRestaurant().getId().equals(restaurantId);
    }

    private boolean matchesFromDate(FoodOrder order) {
        if (fromDate == null) return true;
        return order.getCreatedAt() != null
                && !order.getCreatedAt().toLocalDate().isBefore(fromDate);
    }

    private boolean matchesToDate(FoodOrder order) {
        if (toDate == null) return true;
        return order.getCreatedAt() != null
                && !order.getCreatedAt().toLocalDate().isAfter(toDate);
    }

    private boolean matchesClient(FoodOrder order) {
        if (clientQuery.isEmpty()) return true;
        Client client = order.getClient();
        return client != null && (contains(client.getUsername())
                || contains(client.getName())
                || contains(client.getSurname()));
    }

    private boolean contains(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(clientQuery);
    }
}
