package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.NotificationChannel;

import java.util.List;

public record NotificationSettingsResponse(List<Group> groups) {

    public record Group(String name, List<Item> items) {}

    public record Item(String key, String label, String description, NotificationChannel channel) {}
}
