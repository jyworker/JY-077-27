package com.github.yildizmy.validator;

public record IbanCountryRule(
        String countryCode,
        int length,
        String bbanPattern,
        boolean enabled,
        int grayscalePercent
) {
    public IbanCountryRule {
        if (grayscalePercent < 0) grayscalePercent = 0;
        if (grayscalePercent > 100) grayscalePercent = 100;
    }
}
