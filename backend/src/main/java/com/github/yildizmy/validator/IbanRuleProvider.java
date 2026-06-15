package com.github.yildizmy.validator;

import java.util.Optional;

public interface IbanRuleProvider {

    Optional<IbanCountryRule> getRule(String countryCode);

    void refreshRules(java.util.Map<String, IbanCountryRule> newRules);

    java.util.Map<String, IbanCountryRule> currentRules();
}
