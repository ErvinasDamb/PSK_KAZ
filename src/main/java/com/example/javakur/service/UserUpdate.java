package com.example.javakur.service;

import com.example.javakur.model.VehicleType;

public record UserUpdate(String username, String newPassword, String name, String surname, String email,
                         String deliveryAddress, VehicleType vehicleType) {
}