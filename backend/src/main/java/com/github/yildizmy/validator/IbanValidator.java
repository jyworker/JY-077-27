package com.github.yildizmy.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.regex.Pattern;

@Slf4j
@RequiredArgsConstructor
@Component
public class IbanValidator implements ConstraintValidator<ValidIban, String> {

    private static final long IBAN_MODULUS = 97;

    private final IbanRuleProvider ruleProvider;
    private final IbanRuleProperties ruleProperties;

    @Override
    public boolean isValid(String iban, ConstraintValidatorContext context) {
        if (iban == null || iban.isBlank()) {
            return true;
        }

        String trimmed = iban.replaceAll("\\s+", "").toUpperCase();

        if (trimmed.length() < 2) {
            buildViolation(context, "{validation.iban.format}");
            return false;
        }

        String countryCode = trimmed.substring(0, 2);
        Optional<IbanCountryRule> optRule = ruleProvider.getRule(countryCode);

        if (optRule.isPresent()) {
            return validateWithCountryRule(trimmed, optRule.get(), context);
        }

        if (ruleProperties.isFallbackGeneric()) {
            return validateGeneric(trimmed, context);
        }

        buildViolation(context, "{validation.iban.country.unsupported}");
        return false;
    }

    private boolean validateWithCountryRule(String iban, IbanCountryRule rule, ConstraintValidatorContext context) {
        if (iban.length() != rule.length()) {
            buildViolation(context, "{validation.iban.length}");
            return false;
        }

        if (rule.bbanPattern() != null && !rule.bbanPattern().isBlank()) {
            String bban = iban.substring(4);
            if (!Pattern.matches(rule.bbanPattern(), bban)) {
                buildViolation(context, "{validation.iban.structure}");
                return false;
            }
        }

        if (!validateChecksum(iban)) {
            buildViolation(context, "{validation.iban.checksum}");
            return false;
        }

        return true;
    }

    private boolean validateGeneric(String iban, ConstraintValidatorContext context) {
        int min = ruleProperties.getGenericMinLength();
        int max = ruleProperties.getGenericMaxLength();
        if (iban.length() < min || iban.length() > max) {
            buildViolation(context, "{validation.iban.format}");
            return false;
        }
        if (!validateChecksum(iban)) {
            buildViolation(context, "{validation.iban.checksum}");
            return false;
        }
        return true;
    }

    private boolean validateChecksum(String iban) {
        String reformatted = iban.substring(4) + iban.substring(0, 4);
        long total = 0;
        for (int i = 0; i < reformatted.length(); i++) {
            int charValue = Character.getNumericValue(reformatted.charAt(i));
            if (charValue < 0 || charValue > 35) {
                return false;
            }
            total = (charValue > 9 ? total * 100 : total * 10) + charValue;
            if (total > 999999999L) {
                total = total % IBAN_MODULUS;
            }
        }
        return (total % IBAN_MODULUS) == 1;
    }

    private void buildViolation(ConstraintValidatorContext context, String messageKey) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(messageKey)
                .addConstraintViolation();
    }
}
