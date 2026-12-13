package com.zyntro.api.storefront.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.storefront.cache.RedisStorefrontCacheService;
import com.zyntro.api.storefront.cache.StorefrontCacheService;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import com.zyntro.api.storefront.domain.FlashDeal;
import com.zyntro.api.storefront.domain.MegaMenuNode;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.MegaMenuNodeDto;
import com.zyntro.api.storefront.dto.MegaMenuNodeRequest;
import com.zyntro.api.storefront.repository.FlashDealRepository;
import com.zyntro.api.storefront.repository.MegaMenuNodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MegaMenuService {

    private static final int MAX_DEPTH = 3;
    private static final int MAX_PAGE_SIZE = 48;

    private final MegaMenuNodeRepository megaMenuNodeRepository;
    private final FlashDealRepository flashDealRepository;
    private final StorefrontCacheService cacheService;
    private final StorefrontCacheProperties cacheProperties;

    @Transactional(readOnly = true)
    public List<MegaMenuNodeDto> getMegaMenu(String rawLocale) {
        String locale = normalizeLocale(rawLocale);
        String key = RedisStorefrontCacheService.MEGAMENU_KEY_PREFIX + locale;
        return cacheService.getOrLoad(
                key,
                new TypeReference<List<MegaMenuNodeDto>>() {},
                Duration.ofSeconds(cacheProperties.megaMenuTtlSeconds()),
                () -> buildTree("ar".equals(locale)),
                ignored -> null
        );
    }

    @Transactional(readOnly = true)
    public List<MegaMenuNodeDto> buildTree(boolean arabic) {
        List<MegaMenuNode> nodes = megaMenuNodeRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc();
        Map<UUID, List<MegaMenuNode>> childrenByParent = groupByParent(nodes);
        List<MegaMenuNode> roots = childrenByParent.getOrDefault(null, List.of());

        return roots.stream()
                .map(root -> toDto(root, arabic, childrenByParent, 1))
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<FlashDealDto> getCategoryItems(String slug, String rawLocale, int page, int size) {
        boolean arabic = "ar".equals(normalizeLocale(rawLocale));
        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        Instant now = Instant.now();
        String normalizedSlug = slug.trim().toLowerCase(Locale.ROOT);

        if ("all".equals(normalizedSlug)) {
            Page<FlashDeal> allPage = flashDealRepository.findPageActiveAt(now, pageable);
            return PagedResponse.from(allPage, deal -> FlashDealDto.from(deal, arabic));
        }

        Set<String> targetSlugs = findSlugsFromCachedTree(normalizedSlug);
        if (targetSlugs == null) {
            MegaMenuNode target = megaMenuNodeRepository.findBySlugAndActiveTrue(normalizedSlug)
                    .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));
            targetSlugs = collectDescendantSlugs(target);
        }

        Page<FlashDeal> categoryPage = flashDealRepository.findPageActiveByCategorySlugs(targetSlugs, now, pageable);
        return PagedResponse.from(categoryPage, deal -> FlashDealDto.from(deal, arabic));
    }

    @Transactional
    public MegaMenuNodeDto createNode(MegaMenuNodeRequest request) {
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (megaMenuNodeRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Category slug already exists.", HttpStatus.CONFLICT);
        }

        validateHierarchy(null, request.parentId());

        MegaMenuNode node = new MegaMenuNode();
        applyRequest(node, request, slug);
        MegaMenuNode saved = megaMenuNodeRepository.save(node);
        cacheService.evictAll();
        return MegaMenuNodeDto.from(saved, false, List.of());
    }

    @Transactional
    public MegaMenuNodeDto updateNode(UUID id, MegaMenuNodeRequest request) {
        MegaMenuNode node = megaMenuNodeRepository.findById(id)
                .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND));

        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (!slug.equals(node.getSlug()) && megaMenuNodeRepository.existsBySlug(slug)) {
            throw new AppException("SLUG_IN_USE", "Category slug already exists.", HttpStatus.CONFLICT);
        }

        validateHierarchy(id, request.parentId());
        applyRequest(node, request, slug);
        MegaMenuNode saved = megaMenuNodeRepository.save(node);
        cacheService.evictAll();
        Map<UUID, List<MegaMenuNode>> childrenByParent =
                groupByParent(megaMenuNodeRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc());
        List<MegaMenuNodeDto> children = childrenByParent.getOrDefault(saved.getId(), List.of()).stream()
                .map(child -> toDto(child, false, childrenByParent, 2))
                .toList();
        return MegaMenuNodeDto.from(saved, false, children);
    }

    @Transactional
    public void deleteNode(UUID id) {
        if (!megaMenuNodeRepository.existsById(id)) {
            throw new AppException("CATEGORY_NOT_FOUND", "Category not found.", HttpStatus.NOT_FOUND);
        }
        megaMenuNodeRepository.deleteById(id);
        cacheService.evictAll();
    }

    public static String normalizeLocale(String rawLocale) {
        return (rawLocale != null && rawLocale.trim().equalsIgnoreCase("ar")) ? "ar" : "en";
    }

    private MegaMenuNodeDto toDto(
            MegaMenuNode node,
            boolean arabic,
            Map<UUID, List<MegaMenuNode>> childrenByParent,
            int depth
    ) {
        if (depth >= MAX_DEPTH) {
            return MegaMenuNodeDto.from(node, arabic, List.of());
        }
        List<MegaMenuNode> children = childrenByParent.getOrDefault(node.getId(), List.of());
        List<MegaMenuNodeDto> childDtos = children.stream()
                .map(child -> toDto(child, arabic, childrenByParent, depth + 1))
                .toList();
        return MegaMenuNodeDto.from(node, arabic, childDtos);
    }

    private static Map<UUID, List<MegaMenuNode>> groupByParent(List<MegaMenuNode> nodes) {
        Map<UUID, List<MegaMenuNode>> childrenByParent = new HashMap<>();
        for (MegaMenuNode node : nodes) {
            childrenByParent.computeIfAbsent(node.getParentId(), k -> new ArrayList<>()).add(node);
        }
        return childrenByParent;
    }

    private Set<String> findSlugsFromCachedTree(String slug) {
        List<MegaMenuNodeDto> tree = getMegaMenu("en");
        if (tree == null || tree.isEmpty()) {
            return null;
        }
        MegaMenuNodeDto found = findNodeInDtoTree(tree, slug);
        if (found == null) {
            return null;
        }
        Set<String> slugs = new HashSet<>();
        ArrayDeque<MegaMenuNodeDto> queue = new ArrayDeque<>();
        queue.add(found);
        while (!queue.isEmpty()) {
            MegaMenuNodeDto curr = queue.poll();
            if (slugs.add(curr.slug())) {
                queue.addAll(curr.children());
            }
        }
        return slugs;
    }

    private static MegaMenuNodeDto findNodeInDtoTree(List<MegaMenuNodeDto> nodes, String slug) {
        for (MegaMenuNodeDto node : nodes) {
            if (slug.equalsIgnoreCase(node.slug())) {
                return node;
            }
            MegaMenuNodeDto nested = findNodeInDtoTree(node.children(), slug);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private Set<String> collectDescendantSlugs(MegaMenuNode root) {
        List<MegaMenuNode> allActive = megaMenuNodeRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc();
        Map<UUID, List<MegaMenuNode>> childrenByParent = groupByParent(allActive);

        Set<String> slugs = new HashSet<>();
        ArrayDeque<MegaMenuNode> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            MegaMenuNode current = queue.poll();
            if (slugs.add(current.getSlug())) {
                queue.addAll(childrenByParent.getOrDefault(current.getId(), List.of()));
            }
        }
        return slugs;
    }

    private void validateHierarchy(UUID nodeId, UUID parentId) {
        if (parentId == null) {
            return;
        }
        if (nodeId != null && nodeId.equals(parentId)) {
            throw new AppException("INVALID_CATEGORY_HIERARCHY", "Category cannot be its own parent.", HttpStatus.BAD_REQUEST);
        }

        int ancestorDepth = 1;
        UUID cursorId = parentId;
        Set<UUID> visited = new HashSet<>();
        while (cursorId != null) {
            if (!visited.add(cursorId) || (nodeId != null && nodeId.equals(cursorId))) {
                throw new AppException("INVALID_CATEGORY_HIERARCHY", "Circular category parent hierarchy detected.", HttpStatus.BAD_REQUEST);
            }
            ancestorDepth++;
            if (ancestorDepth > MAX_DEPTH) {
                throw new AppException("INVALID_CATEGORY_HIERARCHY", "Mega-menu depth cannot exceed 3 levels.", HttpStatus.BAD_REQUEST);
            }
            MegaMenuNode parent = megaMenuNodeRepository.findById(cursorId)
                    .orElseThrow(() -> new AppException("CATEGORY_NOT_FOUND", "Parent category not found.", HttpStatus.BAD_REQUEST));
            cursorId = parent.getParentId();
        }

        if (nodeId != null) {
            int descendantDepth = maxDescendantDepth(nodeId);
            if (ancestorDepth + descendantDepth > MAX_DEPTH) {
                throw new AppException("INVALID_CATEGORY_HIERARCHY", "Reparenting would exceed 3 mega-menu levels.", HttpStatus.BAD_REQUEST);
            }
        }
    }

    private int maxDescendantDepth(UUID rootId) {
        Map<UUID, List<MegaMenuNode>> byParent = groupByParent(megaMenuNodeRepository.findAll());
        int maxDepth = 0;
        ArrayDeque<Map.Entry<UUID, Integer>> stack = new ArrayDeque<>();
        stack.push(Map.entry(rootId, 0));
        Set<UUID> seen = new HashSet<>();
        while (!stack.isEmpty()) {
            var entry = stack.pop();
            if (!seen.add(entry.getKey())) {
                continue;
            }
            maxDepth = Math.max(maxDepth, entry.getValue());
            for (MegaMenuNode child : byParent.getOrDefault(entry.getKey(), List.of())) {
                stack.push(Map.entry(child.getId(), entry.getValue() + 1));
            }
        }
        return maxDepth;
    }

    private static void applyRequest(MegaMenuNode node, MegaMenuNodeRequest request, String normalizedSlug) {
        node.setParentId(request.parentId());
        node.setSlug(normalizedSlug);
        node.setNameEn(request.nameEn().trim());
        node.setNameAr(request.nameAr().trim());
        node.setIconKey(request.iconKey().trim());
        node.setItemCount(request.itemCount());
        node.setSortOrder(request.sortOrder());
        node.setActive(request.active());
    }
}
