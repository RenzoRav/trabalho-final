package com.prf.accident_backend.dto;

import java.io.IOException;
import java.io.InputStream;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.HashSet;
import java.util.Set;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CatalogCategory.Validator.class)
public @interface CatalogCategory {
    String value();

    String message() default "Valor fora do catálogo.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<CatalogCategory, String> {
        private static final JsonNode CATALOG = loadCatalog();

        private final Set<String> allowed = new HashSet<>();

        @Override
        public void initialize(CatalogCategory constraint) {
            CATALOG.required(constraint.value()).forEach(category -> allowed.add(category.asString()));
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || allowed.contains(value);
        }

        private static JsonNode loadCatalog() {
            try (InputStream metadata = Validator.class.getResourceAsStream("/metadados.json")) {
                return JsonMapper.builder().build().readTree(metadata).required("features_categoricas");
            } catch (IOException e) {
                throw new IllegalStateException("Não foi possível ler o catálogo de categorias.", e);
            }
        }
    }
}
