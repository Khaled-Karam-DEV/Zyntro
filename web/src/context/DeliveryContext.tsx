"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import { useApp } from "@/context/AppContext";
import {
  DeliveryZone,
  GovernorateWithZones,
  NearestZoneResult,
  UserAddress,
  zyntroApi,
} from "@/lib/api";

const STORAGE_KEY = "zyntro_delivery_zone_v1";

interface StoredDeliverySelection {
  zoneId: string;
  code: string;
  governorateCode: string;
  name: string;
  governorateName: string;
  isExplicit: boolean;
}

interface DeliveryContextValue {
  governorates: GovernorateWithZones[];
  zonesLoading: boolean;
  selectedZone: DeliveryZone | null;
  selectedLabel: string;
  isExplicitSelection: boolean;
  savedAddresses: UserAddress[];
  pickerOpen: boolean;
  openPicker: () => void;
  closePicker: () => void;
  selectZone: (zone: DeliveryZone, options?: { explicit?: boolean }) => void;
  detectNearestByCoords: (lat: number, lng: number) => Promise<NearestZoneResult>;
  matchZoneForAddress: (address: UserAddress) => DeliveryZone | null;
}

const DeliveryContext = createContext<DeliveryContextValue | null>(null);

function parseStoredSelection(raw: string | null): StoredDeliverySelection | null {
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as Partial<StoredDeliverySelection>;
    if (!parsed || typeof parsed.zoneId !== "string" || !parsed.zoneId.trim()) {
      return null;
    }
    return {
      zoneId: parsed.zoneId,
      code: typeof parsed.code === "string" ? parsed.code : "",
      governorateCode: typeof parsed.governorateCode === "string" ? parsed.governorateCode : "",
      name: typeof parsed.name === "string" ? parsed.name : "",
      governorateName: typeof parsed.governorateName === "string" ? parsed.governorateName : "",
      isExplicit: Boolean(parsed.isExplicit),
    };
  } catch {
    return null;
  }
}

function findZoneInTree(
  governorates: GovernorateWithZones[],
  predicate: (zone: DeliveryZone) => boolean
): DeliveryZone | null {
  for (const gov of governorates) {
    for (const zone of gov.zones) {
      if (predicate(zone)) return zone;
    }
  }
  return null;
}

export function DeliveryProvider({ children }: { children: React.ReactNode }) {
  const { locale, user } = useApp();
  const [governorates, setGovernorates] = useState<GovernorateWithZones[]>([]);
  const [zonesLoading, setZonesLoading] = useState(true);
  const [selectedZone, setSelectedZone] = useState<DeliveryZone | null>(null);
  const [isExplicitSelection, setIsExplicitSelection] = useState(false);
  const [savedAddresses, setSavedAddresses] = useState<UserAddress[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);

  const storedRef = useRef<StoredDeliverySelection | null>(null);
  const skipNextPersistRef = useRef(false);
  const hydratedUserIdRef = useRef<string | null>(null);
  const zoneSeqRef = useRef(0);

  const persistSelection = useCallback((zone: DeliveryZone, explicit: boolean) => {
    const payload: StoredDeliverySelection = {
      zoneId: zone.id,
      code: zone.code,
      governorateCode: zone.governorateCode,
      name: zone.name,
      governorateName: zone.governorateName,
      isExplicit: explicit,
    };
    storedRef.current = payload;
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch {
      // Ignore storage quota / private-mode restrictions.
    }
  }, []);

  const selectZone = useCallback(
    (zone: DeliveryZone, options?: { explicit?: boolean }) => {
      const explicit = options?.explicit ?? true;
      setSelectedZone(zone);
      setIsExplicitSelection(explicit);
      persistSelection(zone, explicit);
    },
    [persistSelection]
  );

  // Hydrate initial selection once on mount.
  useEffect(() => {
    try {
      const initial = parseStoredSelection(window.localStorage.getItem(STORAGE_KEY));
      storedRef.current = initial;
      if (initial) {
        setIsExplicitSelection(initial.isExplicit);
      }
    } catch {
      // Ignore storage errors.
    }
  }, []);

  // Load localized governorates and delivery zones whenever locale changes.
  useEffect(() => {
    const controller = new AbortController();
    const seq = ++zoneSeqRef.current;
    setZonesLoading(true);

    zyntroApi
      .getDeliveryZones(locale, { signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted || seq !== zoneSeqRef.current || !res.data) return;
        const nextGovs = res.data.governorates;
        setGovernorates(nextGovs);

        const stored = storedRef.current;
        const matched =
          (stored && findZoneInTree(nextGovs, (z) => z.id === stored.zoneId || (!!stored.code && z.code === stored.code))) ||
          (res.data.defaultZoneId && findZoneInTree(nextGovs, (z) => z.id === res.data!.defaultZoneId)) ||
          nextGovs[0]?.zones[0] ||
          null;

        if (matched) {
          setSelectedZone(matched);
          if (stored && stored.zoneId === matched.id) {
            persistSelection(matched, stored.isExplicit);
          }
        }
      })
      .catch(() => {
        // Leave existing zone state intact on transient offline failures.
      })
      .finally(() => {
        if (!controller.signal.aborted && seq === zoneSeqRef.current) {
          setZonesLoading(false);
        }
      });

    return () => controller.abort();
  }, [locale, persistSelection]);

  // Cross-tab synchronization via Storage Event API.
  useEffect(() => {
    const onStorage = (event: StorageEvent) => {
      if (event.key !== STORAGE_KEY) return;
      const incoming = parseStoredSelection(event.newValue);
      if (!incoming) return;
      storedRef.current = incoming;
      skipNextPersistRef.current = true;
      setIsExplicitSelection(incoming.isExplicit);
      setSelectedZone((prev) => {
        const matched = findZoneInTree(
          governorates,
          (z) => z.id === incoming.zoneId || (!!incoming.code && z.code === incoming.code)
        );
        return matched ?? prev;
      });
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, [governorates]);

  useEffect(() => {
    if (skipNextPersistRef.current) {
      skipNextPersistRef.current = false;
    }
  }, [selectedZone]);

  const matchZoneForAddress = useCallback(
    (address: UserAddress): DeliveryZone | null => {
      if (governorates.length === 0) return null;
      if (address.zoneId) {
        const byId = findZoneInTree(governorates, (z) => z.id === address.zoneId);
        if (byId) return byId;
      }
      const govLower = (address.governorateCode || address.governorate || "").trim().toLowerCase();
      const cityLower = (address.city || "").trim().toLowerCase();
      const areaLower = (address.area || "").trim().toLowerCase();
      return (
        findZoneInTree(governorates, (z) => {
          const matchesGov =
            !govLower ||
            z.governorateCode.toLowerCase() === govLower ||
            z.governorateName.toLowerCase() === govLower;
          if (!matchesGov) return false;
          const zName = z.name.toLowerCase();
          return (
            (!!areaLower && (zName.includes(areaLower) || areaLower.includes(zName))) ||
            (!!cityLower && (zName.includes(cityLower) || cityLower.includes(zName)))
          );
        }) ||
        findZoneInTree(
          governorates,
          (z) =>
            !!govLower &&
            (z.governorateCode.toLowerCase() === govLower ||
              z.governorateName.toLowerCase() === govLower)
        )
      );
    },
    [governorates]
  );

  // Load saved addresses when authenticated and auto-initialize zone from default address
  // only if the user hasn't made an explicit session choice.
  useEffect(() => {
    if (!user) {
      setSavedAddresses([]);
      hydratedUserIdRef.current = null;
      return;
    }
    if (governorates.length === 0) return;

    const controller = new AbortController();
    zyntroApi
      .listAddresses({ signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted || !res.data) return;
        setSavedAddresses(res.data);
        if (hydratedUserIdRef.current !== user.id) {
          hydratedUserIdRef.current = user.id;
          if (!isExplicitSelection) {
            const def = res.data.find((a) => a.isDefault) ?? res.data[0];
            if (def) {
              const matched = matchZoneForAddress(def);
              if (matched) {
                selectZone(matched, { explicit: false });
              }
            }
          }
        }
      })
      .catch(() => {
        // Silent fail — browsing remains unblocked without saved addresses.
      });

    return () => controller.abort();
  }, [user, governorates, isExplicitSelection, matchZoneForAddress, selectZone]);

  const detectNearestByCoords = useCallback(
    async (lat: number, lng: number): Promise<NearestZoneResult> => {
      const res = await zyntroApi.getNearestDeliveryZone(lat, lng, locale);
      if (!res.data) {
        return { inServiceArea: false, distanceKm: null, zone: null };
      }
      if (res.data.inServiceArea && res.data.zone) {
        selectZone(res.data.zone, { explicit: true });
      }
      return res.data;
    },
    [locale, selectZone]
  );

  const selectedLabel = useMemo(() => {
    if (selectedZone) {
      return `${selectedZone.governorateName} · ${selectedZone.name}`;
    }
    if (storedRef.current?.name && storedRef.current?.governorateName) {
      return `${storedRef.current.governorateName} · ${storedRef.current.name}`;
    }
    return locale === "ar" ? "القاهرة · مدينة نصر" : "Cairo · Nasr City";
  }, [selectedZone, locale]);

  const value = useMemo<DeliveryContextValue>(
    () => ({
      governorates,
      zonesLoading,
      selectedZone,
      selectedLabel,
      isExplicitSelection,
      savedAddresses,
      pickerOpen,
      openPicker: () => setPickerOpen(true),
      closePicker: () => setPickerOpen(false),
      selectZone,
      detectNearestByCoords,
      matchZoneForAddress,
    }),
    [
      governorates,
      zonesLoading,
      selectedZone,
      selectedLabel,
      isExplicitSelection,
      savedAddresses,
      pickerOpen,
      selectZone,
      detectNearestByCoords,
      matchZoneForAddress,
    ]
  );

  return <DeliveryContext.Provider value={value}>{children}</DeliveryContext.Provider>;
}

export function useDelivery() {
  const ctx = useContext(DeliveryContext);
  if (!ctx) {
    throw new Error("useDelivery must be used inside <DeliveryProvider>");
  }
  return ctx;
}
