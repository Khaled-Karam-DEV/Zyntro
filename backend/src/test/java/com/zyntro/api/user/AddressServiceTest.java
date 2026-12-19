package com.zyntro.api.user;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.delivery.domain.DeliveryZone;
import com.zyntro.api.delivery.domain.Governorate;
import com.zyntro.api.delivery.repository.DeliveryZoneRepository;
import com.zyntro.api.user.domain.Address;
import com.zyntro.api.user.dto.AddressDto;
import com.zyntro.api.user.dto.AddressRequest;
import com.zyntro.api.user.repository.AddressRepository;
import com.zyntro.api.user.service.AddressService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private DeliveryZoneRepository deliveryZoneRepository;

    private AddressService addressService;

    @BeforeEach
    void setUp() {
        addressService = new AddressService(addressRepository, deliveryZoneRepository);
    }

    @Test
    void createFirstAddressAutomaticallySetsDefault() {
        UUID userId = UUID.randomUUID();
        when(addressRepository.countByUserId(userId)).thenReturn(0L);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        AddressDto dto = addressService.create(userId, new AddressRequest(
                "Home", "Ahmed", "+201001234567", "Cairo", "Nasr City", "Zone 6",
                "12 Abbas El Akkad St", "Floor 3", null, null, false
        ));

        assertThat(dto.isDefault()).isTrue();
        verify(addressRepository).clearDefaultForUser(userId);
    }

    @Test
    void createNormalizesEgyptianLocalPhoneToE164() {
        UUID userId = UUID.randomUUID();
        when(addressRepository.countByUserId(userId)).thenReturn(0L);
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        AddressDto dto = addressService.create(userId, new AddressRequest(
                "Home", "Ahmed", "0100 123 4567", "Cairo", "Nasr City", "Zone 6",
                "12 Abbas El Akkad St", "Floor 3", null, null, false
        ));

        assertThat(dto.phone()).isEqualTo("+201001234567");
    }

    @Test
    void deleteDefaultAddressPromotesNewestRemainingAddress() {
        UUID userId = UUID.randomUUID();
        UUID defaultId = UUID.randomUUID();

        Address toDelete = new Address();
        toDelete.setId(defaultId);
        toDelete.setUserId(userId);
        toDelete.setDefault(true);

        Address fallback = new Address();
        fallback.setId(UUID.randomUUID());
        fallback.setUserId(userId);
        fallback.setDefault(false);

        when(addressRepository.findByIdAndUserId(defaultId, userId)).thenReturn(Optional.of(toDelete));
        when(addressRepository.findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(userId)).thenReturn(List.of(fallback));

        addressService.delete(userId, defaultId);

        verify(addressRepository).delete(toDelete);
        assertThat(fallback.isDefault()).isTrue();
        verify(addressRepository).save(fallback);
    }

    @Test
    void deleteOtherUsersAddressThrowsNotFound() {
        UUID userId = UUID.randomUUID();
        UUID otherAddressId = UUID.randomUUID();
        when(addressRepository.findByIdAndUserId(otherAddressId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.delete(userId, otherAddressId))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("ADDRESS_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    @Test
    void createWithValidZoneIdPersistsCanonicalGovernorateCode() {
        UUID userId = UUID.randomUUID();
        UUID zoneId = UUID.randomUUID();
        Governorate cairo = new Governorate();
        cairo.setCode("cairo");
        DeliveryZone zone = new DeliveryZone();
        zone.setId(zoneId);
        zone.setGovernorate(cairo);

        when(deliveryZoneRepository.findActiveByIdWithGovernorate(zoneId)).thenReturn(Optional.of(zone));
        when(addressRepository.save(any(Address.class))).thenAnswer(inv -> {
            Address a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        AddressDto dto = addressService.create(userId, new AddressRequest(
                "Home", "Ahmed", "01001234567", "Cairo", "Nasr City", "Zone 6",
                "12 Abbas El Akkad St", "Floor 3", null, null, true, zoneId
        ));

        assertThat(dto.zoneId()).isEqualTo(zoneId);
        assertThat(dto.governorateCode()).isEqualTo("cairo");
    }

    @Test
    void createWithUnknownZoneIdThrowsBadRequest() {
        UUID userId = UUID.randomUUID();
        UUID missingZoneId = UUID.randomUUID();
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(missingZoneId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.create(userId, new AddressRequest(
                "Home", "Ahmed", "01001234567", "Cairo", "Nasr City", "Zone 6",
                "12 Abbas El Akkad St", "Floor 3", null, null, true, missingZoneId
        )))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_DELIVERY_ZONE", HttpStatus.BAD_REQUEST);
    }
}
