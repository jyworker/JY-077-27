package com.github.yildizmy.validator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
public class DefaultIbanRuleProvider implements IbanRuleProvider {

    private final AtomicReference<Map<String, IbanCountryRule>> rulesRef =
            new AtomicReference<>(Collections.emptyMap());

    public DefaultIbanRuleProvider(Map<String, IbanCountryRule> initialRules) {
        if (initialRules != null && !initialRules.isEmpty()) {
            this.rulesRef.set(Collections.unmodifiableMap(initialRules));
            log.info("Initialized IBAN rules for {} countries", initialRules.size());
        }
    }

    @Override
    public Optional<IbanCountryRule> getRule(String countryCode) {
        IbanCountryRule rule = rulesRef.get().get(countryCode);
        if (rule == null) {
            return Optional.empty();
        }
        if (!rule.enabled()) {
            return Optional.empty();
        }
        if (rule.grayscalePercent() < 100) {
            int roll = ThreadLocalRandom.current().nextInt(100);
            if (roll >= rule.grayscalePercent()) {
                return Optional.empty();
            }
        }
        return Optional.of(rule);
    }

    @Override
    public void refreshRules(Map<String, IbanCountryRule> newRules) {
        Map<String, IbanCountryRule> snapshot = Collections.unmodifiableMap(newRules);
        rulesRef.set(snapshot);
        log.info("Refreshed IBAN rules: {} countries loaded", snapshot.size());
    }

    @Override
    public Map<String, IbanCountryRule> currentRules() {
        return rulesRef.get();
    }
}
