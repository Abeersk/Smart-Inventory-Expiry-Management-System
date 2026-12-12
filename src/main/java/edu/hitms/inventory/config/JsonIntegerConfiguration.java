package edu.hitms.inventory.config;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;

/**
 * Require JSON integer fields to contain numbers, not numeric strings.
 * Fractional numbers are separately rejected by accept-float-as-int=false.
 * Strict shapes elsewhere: no number→String or number→BigDecimal scalar
 * coercion; String fields receive only JSON strings; BigDecimal fields receive
 * only JSON numeric scalars, not numeric strings.
 */
@Configuration
public class JsonIntegerConfiguration {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer rejectIntegerStrings() {
        return builder -> builder.postConfigurer(objectMapper -> {
            objectMapper.coercionConfigFor(Integer.class)
                    .setCoercion(CoercionInputShape.String, CoercionAction.Fail);
            // String fields (productId, productName, category, supplierName, requestId, ...):
            // reject numeric/boolean scalars rather than coercing them to text.
            objectMapper.coercionConfigFor(String.class)
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
            // BigDecimal unitPrice: JSON numeric scalar required; numeric strings rejected.
            objectMapper.coercionConfigFor(java.math.BigDecimal.class)
                    .setCoercion(CoercionInputShape.String, CoercionAction.Fail);
        });
    }
}
