package com.github.yildizmy.validator;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.iban")
public class IbanRuleProperties {

    private boolean fallbackGeneric = true;
    private int genericMinLength = 15;
    private int genericMaxLength = 34;
    private Map<String, CountryRuleProps> countries = new LinkedHashMap<>();

    @Data
    public static class CountryRuleProps {
        private int length;
        private String bbanPattern;
        private boolean enabled = true;
        private int grayscalePercent = 100;
    }

    @Bean
    public DefaultIbanRuleProvider ibanRuleProvider(IbanRuleProperties props) {
        Map<String, IbanCountryRule> rules = new LinkedHashMap<>();
        props.getCountries().forEach((code, cp) -> {
            IbanCountryRule rule = new IbanCountryRule(
                    code.toUpperCase(),
                    cp.length,
                    cp.bbanPattern,
                    cp.enabled,
                    cp.grayscalePercent
            );
            rules.put(code.toUpperCase(), rule);
        });
        return new DefaultIbanRuleProvider(rules);
    }
}
