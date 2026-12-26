package com.farmsetu.service;

import com.farmsetu.dto.CommonDtos.AddressDto;
import com.farmsetu.dto.CommonDtos.UserDto;
import com.farmsetu.entity.Address;
import com.farmsetu.entity.User;

/** Entity to DTO conversions that are used in several services. */
public final class Mappers {

    private Mappers() {
    }

    /**
     * @param includeAddressLine false for public pages: the street/farm address line is only
     *                           shown to the owner and to the other party of an order.
     */
    public static AddressDto address(Address a, boolean includeAddressLine) {
        if (a == null) {
            return null;
        }
        return new AddressDto(a.getId(), a.getLabel(), includeAddressLine ? a.getAddressLine() : null,
                a.getState(), a.getDistrict(), a.getMandal(), a.getVillage(), a.getPinCode(),
                a.getLatitude(), a.getLongitude(), a.isDefaultAddress());
    }

    public static UserDto user(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getMobile(), u.getEmail(), u.getRole(), u.getStatus());
    }
}
