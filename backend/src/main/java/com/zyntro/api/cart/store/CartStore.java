package com.zyntro.api.cart.store;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public interface CartStore {

    record StoredCartItem(String sku, int quantity, Instant addedAt) {
    }

    record StoredCart(List<StoredCartItem> items, String couponCode) {
        public StoredCart {
            items = items == null ? new ArrayList<>() : new ArrayList<>(items);
        }

        public static StoredCart empty() {
            return new StoredCart(new ArrayList<>(), null);
        }
    }

    StoredCart loadUserCart(String userId);

    void saveUserCart(String userId, StoredCart cart);

    void deleteUserCart(String userId);

    StoredCart loadGuestCart(String guestToken);

    void saveGuestCart(String guestToken, StoredCart cart);

    void deleteGuestCart(String guestToken);
}
