package com.actor.work.review;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record HandoffDeliveryDto(
        String status,
        @JsonProperty("human_review_required")
        @JsonAlias("humanReviewRequired")
        Boolean humanReviewRequired,
        @JsonProperty("delivered_at")
        @JsonAlias("deliveredAt")
        String deliveredAt
) {}
