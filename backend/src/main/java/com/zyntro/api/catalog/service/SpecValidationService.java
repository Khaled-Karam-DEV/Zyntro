package com.zyntro.api.catalog.service;

import com.zyntro.api.catalog.domain.SpecFieldDefinition;
import com.zyntro.api.catalog.domain.SpecFieldType;
import com.zyntro.api.catalog.domain.SpecOption;
import com.zyntro.api.catalog.domain.SpecTemplateDocument;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.catalog.dto.SpecFieldRequest;
import com.zyntro.api.catalog.dto.SpecOptionRequest;
import com.zyntro.api.catalog.dto.SpecValidationResultDto;
import com.zyntro.api.common.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Validates dynamic spec template definitions, backwards-compatible template edits, and product spec payloads. */
@Service
public class SpecValidationService {

    private static final int MAX_TEXT_VALUE_LENGTH = 500;

    public List<SpecFieldDefinition> validateTemplateDefinition(List<SpecFieldRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new AppException("INVALID_SPEC_TEMPLATE", "Spec template must define at least one field.", HttpStatus.BAD_REQUEST);
        }

        Set<String> seenKeys = new HashSet<>();
        List<SpecFieldDefinition> normalizedFields = new ArrayList<>(requests.size());

        for (SpecFieldRequest req : requests) {
            String key = CatalogValidationSupport.normalizeSnakeKey(req.key());
            if (!seenKeys.add(key)) {
                throw new AppException(
                        "INVALID_SPEC_TEMPLATE",
                        "Duplicate spec field key '" + key + "'.",
                        HttpStatus.BAD_REQUEST
                );
            }

            List<SpecOption> normalizedOptions = validateFieldConstraints(key, req);
            normalizedFields.add(SpecFieldDefinition.builder()
                    .key(key)
                    .labelEn(req.labelEn().trim())
                    .labelAr(req.labelAr().trim())
                    .groupEn(req.groupEn().trim())
                    .groupAr(req.groupAr().trim())
                    .dataType(req.dataType())
                    .unitEn(CatalogValidationSupport.cleanOptionalText(req.unitEn()))
                    .unitAr(CatalogValidationSupport.cleanOptionalText(req.unitAr()))
                    .required(req.required())
                    .filterable(req.filterable())
                    .comparable(req.comparable())
                    .allowedValues(normalizedOptions)
                    .minValue(req.minValue())
                    .maxValue(req.maxValue())
                    .sortOrder(req.sortOrder())
                    .build());
        }

        return normalizedFields;
    }

    public void validateCompatibilityOnInUseUpdate(
            SpecTemplateDocument existing,
            List<SpecFieldDefinition> updatedFields
    ) {
        Map<String, SpecFieldDefinition> updatedByKey = updatedFields.stream()
                .collect(Collectors.toMap(SpecFieldDefinition::getKey, Function.identity()));

        for (SpecFieldDefinition oldField : existing.getFields()) {
            SpecFieldDefinition nextField = updatedByKey.get(oldField.getKey());
            if (nextField == null) {
                throw new AppException(
                        "TEMPLATE_BREAKING_CHANGE",
                        "Cannot remove field '" + oldField.getKey() + "' while this template is assigned to categories.",
                        HttpStatus.CONFLICT
                );
            }
            if (oldField.getDataType() != nextField.getDataType()) {
                throw new AppException(
                        "TEMPLATE_BREAKING_CHANGE",
                        "Cannot change dataType of field '" + oldField.getKey() + "' while in use.",
                        HttpStatus.CONFLICT
                );
            }
            if (oldField.getDataType() == SpecFieldType.ENUM || oldField.getDataType() == SpecFieldType.MULTI_ENUM) {
                Set<String> nextOptionValues = nextField.getAllowedValues().stream()
                        .map(SpecOption::getValue)
                        .collect(Collectors.toSet());
                for (SpecOption oldOpt : oldField.getAllowedValues()) {
                    if (!nextOptionValues.contains(oldOpt.getValue())) {
                        throw new AppException(
                                "TEMPLATE_BREAKING_CHANGE",
                                "Cannot delete option '" + oldOpt.getValue() + "' from '" + oldField.getKey()
                                        + "'; mark deprecated=true instead.",
                                HttpStatus.CONFLICT
                        );
                    }
                }
            }
            if (oldField.getDataType() == SpecFieldType.NUMBER) {
                validateNumericBoundsNotTightened(oldField, nextField);
            }
        }
    }

    public boolean fieldsChanged(List<SpecFieldDefinition> a, List<SpecFieldDefinition> b) {
        return !Objects.equals(a, b);
    }

    public SpecValidationResultDto validateSpecs(
            SpecTemplateDocument template,
            String categorySlug,
            String inheritedFromCategorySlug,
            Map<String, Object> specs,
            boolean strict
    ) {
        return validateSpecs(template, categorySlug, inheritedFromCategorySlug, specs, strict, true);
    }

    public SpecValidationResultDto validateSpecs(
            SpecTemplateDocument template,
            String categorySlug,
            String inheritedFromCategorySlug,
            Map<String, Object> specs,
            boolean strict,
            boolean requireMandatoryFields
    ) {
        Map<String, Object> safeSpecs = specs == null ? Map.of() : specs;
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();

        Map<String, SpecFieldDefinition> fieldsByKey = template.getFields().stream()
                .collect(Collectors.toMap(SpecFieldDefinition::getKey, Function.identity()));

        for (String key : safeSpecs.keySet()) {
            if (!fieldsByKey.containsKey(key)) {
                if (strict) {
                    fieldErrors.put(key, "Unknown specification key for template '" + template.getSlug() + "'.");
                } else {
                    warnings.add("Unknown specification key '" + key + "' ignored.");
                }
            }
        }

        for (SpecFieldDefinition field : template.getFields()) {
            Object rawValue = safeSpecs.get(field.getKey());
            if (isMissingValue(rawValue)) {
                if (requireMandatoryFields && field.isRequired()) {
                    fieldErrors.put(field.getKey(), "Field '" + field.getKey() + "' is required.");
                }
                continue;
            }
            String err = validateTypedValue(field, rawValue);
            if (err != null) {
                fieldErrors.put(field.getKey(), err);
            }
        }

        return new SpecValidationResultDto(
                fieldErrors.isEmpty(),
                categorySlug,
                template.getSlug(),
                template.getSchemaVersion(),
                inheritedFromCategorySlug,
                fieldErrors,
                warnings
        );
    }

    private List<SpecOption> validateFieldConstraints(String key, SpecFieldRequest req) {
        boolean isEnum = req.dataType() == SpecFieldType.ENUM || req.dataType() == SpecFieldType.MULTI_ENUM;
        boolean isNumber = req.dataType() == SpecFieldType.NUMBER;

        if (!isNumber && (req.minValue() != null || req.maxValue() != null)) {
            throw new AppException(
                    "INVALID_SPEC_TEMPLATE",
                    "Field '" + key + "' of type " + req.dataType() + " cannot specify minValue/maxValue.",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (isNumber && req.minValue() != null && req.maxValue() != null
                && req.minValue().compareTo(req.maxValue()) > 0) {
            throw new AppException(
                    "INVALID_SPEC_TEMPLATE",
                    "Field '" + key + "' has minValue greater than maxValue.",
                    HttpStatus.BAD_REQUEST
            );
        }

        List<SpecOptionRequest> rawOptions = req.allowedValues() == null ? List.of() : req.allowedValues();
        if (!isEnum) {
            if (!rawOptions.isEmpty()) {
                throw new AppException(
                        "INVALID_SPEC_TEMPLATE",
                        "Field '" + key + "' of type " + req.dataType() + " cannot define allowedValues.",
                        HttpStatus.BAD_REQUEST
                );
            }
            return List.of();
        }

        if (rawOptions.isEmpty()) {
            throw new AppException(
                    "INVALID_SPEC_TEMPLATE",
                    "Field '" + key + "' of type " + req.dataType() + " requires non-empty allowedValues.",
                    HttpStatus.BAD_REQUEST
            );
        }

        Set<String> seenOptionValues = new HashSet<>();
        List<SpecOption> normalized = new ArrayList<>(rawOptions.size());
        for (SpecOptionRequest opt : rawOptions) {
            String value = opt.value().trim();
            if (!seenOptionValues.add(value)) {
                throw new AppException(
                        "INVALID_SPEC_TEMPLATE",
                        "Field '" + key + "' contains duplicate option value '" + value + "'.",
                        HttpStatus.BAD_REQUEST
                );
            }
            normalized.add(SpecOption.builder()
                    .value(value)
                    .labelEn(opt.labelEn().trim())
                    .labelAr(opt.labelAr().trim())
                    .deprecated(opt.deprecated())
                    .build());
        }
        return normalized;
    }

    private void validateNumericBoundsNotTightened(SpecFieldDefinition oldField, SpecFieldDefinition nextField) {
        if (oldField.getMinValue() == null && nextField.getMinValue() != null) {
            throw new AppException(
                    "TEMPLATE_BREAKING_CHANGE",
                    "Cannot add a lower bound to numeric field '" + oldField.getKey() + "' while in use.",
                    HttpStatus.CONFLICT
            );
        }
        if (oldField.getMinValue() != null && nextField.getMinValue() != null
                && nextField.getMinValue().compareTo(oldField.getMinValue()) > 0) {
            throw new AppException(
                    "TEMPLATE_BREAKING_CHANGE",
                    "Cannot raise minValue on field '" + oldField.getKey() + "' while in use.",
                    HttpStatus.CONFLICT
            );
        }
        if (oldField.getMaxValue() == null && nextField.getMaxValue() != null) {
            throw new AppException(
                    "TEMPLATE_BREAKING_CHANGE",
                    "Cannot add an upper bound to numeric field '" + oldField.getKey() + "' while in use.",
                    HttpStatus.CONFLICT
            );
        }
        if (oldField.getMaxValue() != null && nextField.getMaxValue() != null
                && nextField.getMaxValue().compareTo(oldField.getMaxValue()) < 0) {
            throw new AppException(
                    "TEMPLATE_BREAKING_CHANGE",
                    "Cannot lower maxValue on field '" + oldField.getKey() + "' while in use.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private String validateTypedValue(SpecFieldDefinition field, Object rawValue) {
        return switch (field.getDataType()) {
            case TEXT -> validateText(rawValue);
            case NUMBER -> validateNumber(field, rawValue);
            case BOOLEAN -> rawValue instanceof Boolean ? null : "Expected a boolean value (true/false).";
            case ENUM -> validateEnum(field, rawValue);
            case MULTI_ENUM -> validateMultiEnum(field, rawValue);
        };
    }

    private String validateText(Object rawValue) {
        if (!(rawValue instanceof String str)) {
            return "Expected a text string.";
        }
        if (str.trim().isEmpty()) {
            return "Text value cannot be blank.";
        }
        if (str.length() > MAX_TEXT_VALUE_LENGTH) {
            return "Text value exceeds " + MAX_TEXT_VALUE_LENGTH + " characters.";
        }
        return null;
    }

    private String validateNumber(SpecFieldDefinition field, Object rawValue) {
        if (!(rawValue instanceof Number num)) {
            return "Expected a numeric JSON value (strings are not coerced).";
        }
        if (rawValue instanceof Double d && !Double.isFinite(d)) {
            return "Numeric value must be finite.";
        }
        if (rawValue instanceof Float f && !Float.isFinite(f)) {
            return "Numeric value must be finite.";
        }
        BigDecimal numeric;
        try {
            numeric = rawValue instanceof BigDecimal bd ? bd : new BigDecimal(num.toString());
        } catch (NumberFormatException ex) {
            return "Invalid numeric value.";
        }

        if (field.getMinValue() != null && numeric.compareTo(field.getMinValue()) < 0) {
            return "Value " + numeric.toPlainString() + " is below minimum " + field.getMinValue().toPlainString() + ".";
        }
        if (field.getMaxValue() != null && numeric.compareTo(field.getMaxValue()) > 0) {
            return "Value " + numeric.toPlainString() + " exceeds maximum " + field.getMaxValue().toPlainString() + ".";
        }
        return null;
    }

    private String validateEnum(SpecFieldDefinition field, Object rawValue) {
        if (!(rawValue instanceof String str)) {
            return "Expected an enum option string.";
        }
        Map<String, SpecOption> optionMap = buildOptionMap(field);
        SpecOption match = optionMap.get(str.trim());
        if (match == null) {
            return "Unsupported option '" + str + "'.";
        }
        if (match.isDeprecated()) {
            return "Option '" + match.getValue() + "' is deprecated.";
        }
        return null;
    }

    private String validateMultiEnum(SpecFieldDefinition field, Object rawValue) {
        if (!(rawValue instanceof List<?> list)) {
            return "Expected an array of option strings.";
        }
        if (list.isEmpty()) {
            return field.isRequired() ? "At least one option is required." : null;
        }
        Map<String, SpecOption> optionMap = buildOptionMap(field);
        Set<String> seen = new HashSet<>();
        for (Object item : list) {
            if (!(item instanceof String str)) {
                return "All items in multi-enum array must be strings.";
            }
            String trimmed = str.trim();
            SpecOption match = optionMap.get(trimmed);
            if (match == null) {
                return "Unsupported option '" + trimmed + "'.";
            }
            if (match.isDeprecated()) {
                return "Option '" + match.getValue() + "' is deprecated.";
            }
            if (!seen.add(trimmed)) {
                return "Duplicate option '" + trimmed + "' is not allowed.";
            }
        }
        return null;
    }

    private Map<String, SpecOption> buildOptionMap(SpecFieldDefinition field) {
        Map<String, SpecOption> map = new HashMap<>();
        if (field.getAllowedValues() != null) {
            for (SpecOption opt : field.getAllowedValues()) {
                map.put(opt.getValue(), opt);
            }
        }
        return map;
    }

    private boolean isMissingValue(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String s) {
            return s.isBlank();
        }
        if (value instanceof Collection<?> c) {
            return c.isEmpty();
        }
        return false;
    }
}
