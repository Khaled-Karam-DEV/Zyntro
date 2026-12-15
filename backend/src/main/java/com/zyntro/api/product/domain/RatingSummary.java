package com.zyntro.api.product.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RatingSummary {

    @Field(targetType = FieldType.DECIMAL128)
    @Builder.Default
    private BigDecimal averageRating = BigDecimal.ZERO.setScale(2);

    private int reviewCount;
    private int verifiedReviewCount;
    private int star1;
    private int star2;
    private int star3;
    private int star4;
    private int star5;

    public static RatingSummary empty() {
        return RatingSummary.builder()
                .averageRating(new BigDecimal("0.00"))
                .reviewCount(0)
                .verifiedReviewCount(0)
                .star1(0)
                .star2(0)
                .star3(0)
                .star4(0)
                .star5(0)
                .build();
    }

    public Map<Integer, Integer> toDistributionMap() {
        Map<Integer, Integer> map = new LinkedHashMap<>();
        map.put(5, star5);
        map.put(4, star4);
        map.put(3, star3);
        map.put(2, star2);
        map.put(1, star1);
        return map;
    }
}
