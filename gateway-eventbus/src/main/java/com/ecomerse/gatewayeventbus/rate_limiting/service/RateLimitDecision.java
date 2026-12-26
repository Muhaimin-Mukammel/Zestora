package com.ecomerse.gatewayeventbus.rate_limiting.service;

public record RateLimitDecision(boolean allowed, double remainingTokens) {
    public static RateLimitDecision denied(double remaining) {
        return new RateLimitDecision(false, remaining);
    }
}