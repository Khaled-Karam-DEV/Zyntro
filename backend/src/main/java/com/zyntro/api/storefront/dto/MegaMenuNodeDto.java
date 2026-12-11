package com.zyntro.api.storefront.dto;

import com.zyntro.api.storefront.domain.MegaMenuNode;

import java.util.List;
import java.util.UUID;

public record MegaMenuNodeDto(
        UUID id,
        String slug,
        String name,
        String iconKey,
        int itemCount,
        List<MegaMenuNodeDto> children
) {
    public static MegaMenuNodeDto from(MegaMenuNode node, boolean arabic, List<MegaMenuNodeDto> children) {
        return new MegaMenuNodeDto(
                node.getId(),
                node.getSlug(),
                arabic ? node.getNameAr() : node.getNameEn(),
                node.getIconKey(),
                node.getItemCount(),
                children
        );
    }
}
