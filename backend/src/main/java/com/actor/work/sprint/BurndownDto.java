package com.actor.work.sprint;

import java.util.List;

public record BurndownDto(
        int totalPoints,
        int completedPoints,
        List<BurndownPoint> ideal,
        List<BurndownPoint> actual
) {
    public record BurndownPoint(String date, int remaining) {}
}
