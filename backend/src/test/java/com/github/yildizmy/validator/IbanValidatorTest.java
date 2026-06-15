package com.github.yildizmy.validator;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IbanValidatorTest {

    @Mock
    private ConstraintValidatorContext context;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder violationBuilder;

    private DefaultIbanRuleProvider ruleProvider;
    private IbanRuleProperties ruleProperties;
    private IbanValidator validator;

    @BeforeEach
    void setUp() {
        Map<String, IbanCountryRule> rules = new LinkedHashMap<>();
        rules.put("DE", new IbanCountryRule("DE", 22, "\\d{18}", true, 100));
        rules.put("GB", new IbanCountryRule("GB", 22, "[A-Z]{4}\\d{14}", true, 100));
        rules.put("FR", new IbanCountryRule("FR", 27, "\\d{10}[A-Z0-9]{11}\\d{2}", true, 100));
        rules.put("CH", new IbanCountryRule("CH", 21, "\\d{17}", true, 100));
        rules.put("XX", new IbanCountryRule("XX", 20, "\\d{16}", false, 100));

        ruleProvider = new DefaultIbanRuleProvider(rules);

        ruleProperties = new IbanRuleProperties();
        ruleProperties.setFallbackGeneric(true);
        ruleProperties.setGenericMinLength(15);
        ruleProperties.setGenericMaxLength(34);

        validator = new IbanValidator(ruleProvider, ruleProperties);

        when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(violationBuilder);
        when(violationBuilder.addConstraintViolation()).thenReturn(context);
    }

    @Test
    void isValid_validGermanIban_returnsTrue() {
        assertTrue(validator.isValid("DE89370400440532013000", context));
    }

    @Test
    void isValid_validBritishIban_returnsTrue() {
        assertTrue(validator.isValid("GB29NWBK60161331926819", context));
    }

    @Test
    void isValid_validFrenchIban_returnsTrue() {
        assertTrue(validator.isValid("FR1420041010050500013M02606", context));
    }

    @Test
    void isValid_validSwissIban_returnsTrue() {
        assertTrue(validator.isValid("CH9300762011623852957", context));
    }

    @Test
    void isValid_wrongLengthForCountry_returnsFalse() {
        assertFalse(validator.isValid("DE8937040044053201300", context));
    }

    @Test
    void isValid_checksumFailure_returnsFalse() {
        assertFalse(validator.isValid("DE00370400440532013000", context));
    }

    @Test
    void isValid_unknownCountryWithFallback_returnsTrueForValidGeneric() {
        assertTrue(validator.isValid("NO9386011117947", context));
    }

    @Test
    void isValid_unknownCountryWithoutFallback_returnsFalse() {
        ruleProperties.setFallbackGeneric(false);
        assertFalse(validator.isValid("NO9386011117947", context));
    }

    @Test
    void isValid_disabledCountryRule_fallsBackToGeneric() {
        assertFalse(validator.isValid("XX", context));
    }

    @Test
    void isValid_nullIban_returnsTrue() {
        assertTrue(validator.isValid(null, context));
    }

    @Test
    void isValid_blankIban_returnsTrue() {
        assertTrue(validator.isValid("   ", context));
    }

    @Test
    void isValid_tooShort_returnsFalse() {
        assertFalse(validator.isValid("D", context));
    }

    @Test
    void refreshRules_newRulesTakeEffect() {
        Map<String, IbanCountryRule> newRules = new LinkedHashMap<>();
        newRules.put("DE", new IbanCountryRule("DE", 22, "\\d{18}", true, 100));
        newRules.put("IT", new IbanCountryRule("IT", 27, "[A-Z]\\d{10}\\d{12}", true, 100));

        ruleProvider.refreshRules(newRules);

        assertTrue(validator.isValid("DE89370400440532013000", context));
    }

    @Test
    void refreshRules_removingCountryFallsBackToGeneric() {
        Map<String, IbanCountryRule> newRules = new LinkedHashMap<>();
        newRules.put("DE", new IbanCountryRule("DE", 22, "\\d{18}", true, 100));

        ruleProvider.refreshRules(newRules);

        assertTrue(validator.isValid("GB29NWBK60161331926819", context));
    }

    @Test
    void grayscale_partialRollout_someTrafficSeesRule() {
        Map<String, IbanCountryRule> rules = new LinkedHashMap<>();
        rules.put("CH", new IbanCountryRule("CH", 21, "\\d{17}", true, 50));
        DefaultIbanRuleProvider grayscaleProvider = new DefaultIbanRuleProvider(rules);

        IbanRuleProperties noFallback = new IbanRuleProperties();
        noFallback.setFallbackGeneric(false);
        noFallback.setGenericMinLength(15);
        noFallback.setGenericMaxLength(34);

        IbanValidator grayscaleValidator = new IbanValidator(grayscaleProvider, noFallback);

        int hitCount = 0;
        int missCount = 0;
        int iterations = 1000;
        for (int i = 0; i < iterations; i++) {
            if (grayscaleValidator.isValid("CH9300762011623852957", context)) {
                hitCount++;
            } else {
                missCount++;
            }
        }
        assertTrue(hitCount > 100, "Grayscale 50% should see some hits, got " + hitCount);
        assertTrue(missCount > 100, "Grayscale 50% should see some misses, got " + missCount);
    }

    @Test
    void currentRules_returnsSnapshot() {
        Map<String, IbanCountryRule> rules = ruleProvider.currentRules();
        assertEquals(5, rules.size());
        assertTrue(rules.containsKey("DE"));
        assertTrue(rules.containsKey("GB"));
    }

    @Test
    void isValid_ibanWithSpaces_handledCorrectly() {
        assertTrue(validator.isValid("DE89 3704 0044 0532 0130 00", context));
    }

    @Test
    void isValid_lowercaseIban_convertedToUppercase() {
        assertTrue(validator.isValid("de89370400440532013000", context));
    }
}
