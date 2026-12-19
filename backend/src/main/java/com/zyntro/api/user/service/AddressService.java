package com.zyntro.api.user.service;

import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.util.PhoneNormalizer;
import com.zyntro.api.delivery.domain.DeliveryZone;
import com.zyntro.api.delivery.repository.DeliveryZoneRepository;
import com.zyntro.api.user.domain.Address;
import com.zyntro.api.user.dto.AddressDto;
import com.zyntro.api.user.dto.AddressRequest;
import com.zyntro.api.user.repository.AddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;
    private final DeliveryZoneRepository deliveryZoneRepository;

    @Transactional(readOnly = true)
    public List<AddressDto> list(UUID userId) {
        return addressRepository.findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(userId)
                .stream()
                .map(AddressDto::from)
                .toList();
    }

    @Transactional
    public AddressDto create(UUID userId, AddressRequest request) {
        boolean shouldBeDefault = request.isDefault() || addressRepository.countByUserId(userId) == 0;
        if (shouldBeDefault) {
            addressRepository.clearDefaultForUser(userId);
        }

        Address address = new Address();
        address.setUserId(userId);
        applyFields(address, request);
        address.setDefault(shouldBeDefault);

        return AddressDto.from(addressRepository.save(address));
    }

    @Transactional
    public AddressDto update(UUID userId, UUID addressId, AddressRequest request) {
        Address address = findOwnedAddress(userId, addressId);
        applyFields(address, request);

        if (request.isDefault() && !address.isDefault()) {
            addressRepository.clearDefaultForUser(userId);
            address.setDefault(true);
        }

        return AddressDto.from(addressRepository.save(address));
    }

    @Transactional
    public AddressDto setDefault(UUID userId, UUID addressId) {
        Address address = findOwnedAddress(userId, addressId);
        addressRepository.clearDefaultForUser(userId);
        address.setDefault(true);
        return AddressDto.from(addressRepository.save(address));
    }

    @Transactional
    public void delete(UUID userId, UUID addressId) {
        Address address = findOwnedAddress(userId, addressId);
        boolean wasDefault = address.isDefault();
        addressRepository.delete(address);

        if (wasDefault) {
            addressRepository.findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(userId)
                    .stream()
                    .findFirst()
                    .ifPresent(next -> {
                        next.setDefault(true);
                        addressRepository.save(next);
                    });
        }
    }

    private Address findOwnedAddress(UUID userId, UUID addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new AppException("ADDRESS_NOT_FOUND", "Address not found.", HttpStatus.NOT_FOUND));
    }

    private void applyFields(Address address, AddressRequest request) {
        address.setLabel(request.label().trim());
        address.setRecipientName(request.recipientName().trim());
        address.setPhone(PhoneNormalizer.normalizeRequired(request.phone()));
        address.setGovernorate(request.governorate().trim());
        address.setCity(request.city().trim());
        address.setArea(request.area() != null ? request.area().trim() : null);
        address.setStreetAddress(request.streetAddress().trim());
        address.setBuildingFloorApt(request.buildingFloorApt() != null ? request.buildingFloorApt().trim() : null);
        address.setLatitude(request.latitude());
        address.setLongitude(request.longitude());
        if (request.zoneId() != null) {
            DeliveryZone zone = deliveryZoneRepository.findActiveByIdWithGovernorate(request.zoneId())
                    .orElseThrow(() -> new AppException(
                            "INVALID_DELIVERY_ZONE",
                            "Selected delivery zone is not available.",
                            HttpStatus.BAD_REQUEST
                    ));
            address.setZoneId(zone.getId());
            address.setGovernorateCode(zone.getGovernorate().getCode());
        } else {
            address.setZoneId(null);
            address.setGovernorateCode(null);
        }
    }
}
