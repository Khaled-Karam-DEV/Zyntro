package com.zyntro.api.storefront.service;

import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.storefront.cache.StorefrontCacheService;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import com.zyntro.api.storefront.domain.FlashDeal;
import com.zyntro.api.storefront.domain.MegaMenuNode;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.MegaMenuNodeDto;
import com.zyntro.api.storefront.dto.MegaMenuNodeRequest;
import com.zyntro.api.storefront.repository.FlashDealRepository;
import com.zyntro.api.storefront.repository.MegaMenuNodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MegaMenuServiceTest {

    @Mock
    private MegaMenuNodeRepository nodeRepository;
    @Mock
    private FlashDealRepository dealRepository;
    @Mock
    private StorefrontCacheService cacheService;

    private MegaMenuService service;

    @BeforeEach
    void setUp() {
        service = new MegaMenuService(
                nodeRepository,
                dealRepository,
                cacheService,
                new StorefrontCacheProperties(300, 900, 5, 15)
        );
    }

    @Test
    void buildTreeConstructsThreeLevelHierarchy() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        UUID grandChildId = UUID.randomUUID();

        MegaMenuNode root = node(rootId, null, "phones", "Smartphones", "الهواتف");
        MegaMenuNode child = node(childId, rootId, "flagships", "Flagship phones", "هواتف رائدة");
        MegaMenuNode grand = node(grandChildId, childId, "5g-flagships", "5G phones", "هواتف 5G");

        when(nodeRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc())
                .thenReturn(List.of(root, child, grand));

        List<MegaMenuNodeDto> tree = service.buildTree(true);

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).name()).isEqualTo("الهواتف");
        assertThat(tree.get(0).children()).hasSize(1);
        assertThat(tree.get(0).children().get(0).children()).hasSize(1);
        assertThat(tree.get(0).children().get(0).children().get(0).name()).isEqualTo("هواتف 5G");
    }

    @Test
    void createNodeRejectsDepthExceedingThreeLevels() {
        UUID l1 = UUID.randomUUID();
        UUID l2 = UUID.randomUUID();
        UUID l3 = UUID.randomUUID();

        when(nodeRepository.existsBySlug("l4")).thenReturn(false);
        when(nodeRepository.findById(l3)).thenReturn(Optional.of(node(l3, l2, "l3", "L3", "L3")));
        when(nodeRepository.findById(l2)).thenReturn(Optional.of(node(l2, l1, "l2", "L2", "L2")));

        assertThatThrownBy(() -> service.createNode(
                new MegaMenuNodeRequest(l3, "l4", "Level 4", "مستوى 4", "tv", 0, 1, true)
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_CATEGORY_HIERARCHY", HttpStatus.BAD_REQUEST);
    }

    @Test
    void updateNodeRejectsCircularParentHierarchy() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        MegaMenuNode nodeA = node(a, null, "a", "A", "أ");
        MegaMenuNode nodeB = node(b, a, "b", "B", "ب");

        when(nodeRepository.findById(a)).thenReturn(Optional.of(nodeA));
        when(nodeRepository.findById(b)).thenReturn(Optional.of(nodeB));

        assertThatThrownBy(() -> service.updateNode(
                a,
                new MegaMenuNodeRequest(b, "a", "A", "أ", "tv", 0, 1, true)
        ))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_CATEGORY_HIERARCHY", HttpStatus.BAD_REQUEST);
    }

    @Test
    void getCategoryItemsClampsPaginationAndIncludesDescendantSlugs() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        MegaMenuNode root = node(rootId, null, "phones", "Smartphones", "الهواتف");
        MegaMenuNode child = node(childId, rootId, "5g-flagships", "5G", "5G");

        FlashDeal deal = new FlashDeal();
        deal.setId(UUID.randomUUID());
        deal.setCategorySlug("5g-flagships");
        deal.setTitleEn("Galaxy S25 Ultra");
        deal.setTitleAr("جالاكسي");
        deal.setBrand("Samsung");
        deal.setSpecSummary("200MP");
        deal.setIconKey("smartphone");
        deal.setOriginalPrice(BigDecimal.valueOf(65000));
        deal.setDealPrice(BigDecimal.valueOf(59999));
        deal.setMonthlyInstallment(BigDecimal.valueOf(1667));
        deal.setRating(BigDecimal.valueOf(4.9));
        deal.setStartsAt(Instant.now().minusSeconds(60));
        deal.setEndsAt(Instant.now().plusSeconds(3600));

        when(nodeRepository.findBySlugAndActiveTrue("phones")).thenReturn(Optional.of(root));
        when(nodeRepository.findAllByActiveTrueOrderBySortOrderAscNameEnAsc()).thenReturn(List.of(root, child));
        when(dealRepository.findPageActiveByCategorySlugs(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(deal)));

        PagedResponse<FlashDealDto> result = service.getCategoryItems("phones", "en", -2, 200);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(dealRepository).findPageActiveByCategorySlugs(
                argThat(slugs -> slugs.contains("phones") && slugs.contains("5g-flagships")),
                any(Instant.class),
                pageableCaptor.capture()
        );
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(48);
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).discountPercent()).isEqualTo(8);
    }

    private static MegaMenuNode node(UUID id, UUID parentId, String slug, String en, String ar) {
        MegaMenuNode n = new MegaMenuNode();
        n.setId(id);
        n.setParentId(parentId);
        n.setSlug(slug);
        n.setNameEn(en);
        n.setNameAr(ar);
        n.setIconKey("smartphone");
        n.setActive(true);
        return n;
    }
}
