"use client";

import React, { useEffect, useMemo, useState } from "react";
import {
  Check,
  Crosshair,
  Home,
  Loader2,
  MapPin,
  Search,
  X,
} from "lucide-react";
import { useApp } from "@/context/AppContext";
import { useDelivery } from "@/context/DeliveryContext";
import { DeliveryZone, UserAddress } from "@/lib/api";
import { formatNumber, formatPrice } from "@/lib/format";

export function LocationPickerModal() {
  const { locale, t, user } = useApp();
  const {
    governorates,
    zonesLoading,
    selectedZone,
    savedAddresses,
    pickerOpen,
    closePicker,
    selectZone,
    detectNearestByCoords,
    matchZoneForAddress,
  } = useDelivery();

  const [activeGovCode, setActiveGovCode] = useState<string>("ALL");
  const [searchQuery, setSearchQuery] = useState("");
  const [locating, setLocating] = useState(false);
  const [geoMessage, setGeoMessage] = useState<string | null>(null);

  useEffect(() => {
    if (!pickerOpen) return;
    setGeoMessage(null);
    setSearchQuery("");
    if (selectedZone?.governorateCode) {
      setActiveGovCode(selectedZone.governorateCode);
    } else {
      setActiveGovCode("ALL");
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") closePicker();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [pickerOpen, selectedZone?.governorateCode, closePicker]);

  const filteredZones = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const out: DeliveryZone[] = [];
    for (const gov of governorates) {
      if (!q && activeGovCode !== "ALL" && gov.code !== activeGovCode) continue;
      for (const zone of gov.zones) {
        if (q) {
          const hay = `${zone.name} ${zone.governorateName} ${zone.code} ${zone.governorateCode}`.toLowerCase();
          if (!hay.includes(q)) continue;
        }
        out.push(zone);
      }
    }
    return out;
  }, [governorates, activeGovCode, searchQuery]);

  if (!pickerOpen) return null;

  const handleUseMyLocation = () => {
    setGeoMessage(null);
    if (typeof navigator === "undefined" || !navigator.geolocation) {
      setGeoMessage(t.locationUnsupportedError);
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          const result = await detectNearestByCoords(
            pos.coords.latitude,
            pos.coords.longitude
          );
          if (result.inServiceArea && result.zone) {
            closePicker();
          } else {
            setGeoMessage(t.locationOutsideEgypt);
          }
        } catch {
          setGeoMessage(t.locationUnsupportedError);
        } finally {
          setLocating(false);
        }
      },
      (err) => {
        setLocating(false);
        setGeoMessage(
          err.code === err.PERMISSION_DENIED
            ? t.locationDeniedError
            : t.locationUnsupportedError
        );
      },
      { enableHighAccuracy: false, timeout: 8000, maximumAge: 60000 }
    );
  };

  const handlePickAddress = (address: UserAddress) => {
    const zone = matchZoneForAddress(address);
    if (zone) {
      selectZone(zone, { explicit: true });
      closePicker();
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={t.locationModalTitle}
      onClick={closePicker}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 backdrop-blur-sm p-4"
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[85vh] w-full max-w-xl flex-col rounded-[16px] bg-[var(--bg-surface)] shadow-2xl overflow-hidden"
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-4 border-b border-[var(--border-hairline)] px-5 py-4">
          <div className="space-y-1">
            <h2 className="text-base font-bold text-[var(--text-primary)]">
              {t.locationModalTitle}
            </h2>
            <p className="text-xs text-[var(--text-secondary)] leading-relaxed">
              {t.locationModalSubtitle}
            </p>
          </div>
          <button
            type="button"
            onClick={closePicker}
            aria-label={t.closeModalLabel}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85 cursor-pointer transition-opacity"
          >
            <X className="h-4 w-4" strokeWidth={1.75} />
          </button>
        </div>

        {/* Controls */}
        <div className="space-y-3 border-b border-[var(--border-hairline)] px-5 py-4">
          <button
            type="button"
            onClick={handleUseMyLocation}
            disabled={locating}
            className="flex h-11 w-full items-center justify-center gap-2 rounded-full bg-[var(--accent)] px-4 text-sm font-semibold text-white hover:opacity-90 disabled:opacity-60 cursor-pointer transition-opacity"
          >
            {locating ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Crosshair className="h-4 w-4" strokeWidth={1.75} />
            )}
            <span>{locating ? t.locatingLabel : t.useMyLocation}</span>
          </button>

          {geoMessage && (
            <p
              role="status"
              className="rounded-[10px] bg-[var(--bg-raised)] px-3 py-2 text-xs text-[var(--text-primary)]"
            >
              {geoMessage}
            </p>
          )}

          {/* Search box */}
          <div className="relative">
            <Search
              className="pointer-events-none absolute start-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
              strokeWidth={1.75}
            />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t.searchAreaPlaceholder}
              className="h-10 w-full rounded-full bg-[var(--bg-raised)] ps-10 pe-4 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]"
            />
          </div>

          {/* Governorate filter pills */}
          {!searchQuery.trim() && governorates.length > 0 && (
            <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
              <button
                type="button"
                onClick={() => setActiveGovCode("ALL")}
                className={`h-8 shrink-0 rounded-full px-3 text-xs font-medium cursor-pointer transition-colors ${
                  activeGovCode === "ALL"
                    ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                    : "bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85"
                }`}
              >
                {t.allGovernorates}
              </button>
              {governorates.map((gov) => {
                const active = activeGovCode === gov.code;
                return (
                  <button
                    key={gov.id}
                    type="button"
                    onClick={() => setActiveGovCode(gov.code)}
                    className={`h-8 shrink-0 rounded-full px-3 text-xs font-medium cursor-pointer transition-colors ${
                      active
                        ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                        : "bg-[var(--bg-raised)] text-[var(--text-primary)] hover:opacity-85"
                    }`}
                  >
                    {gov.name}
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Scrollable content */}
        <div className="flex-1 overflow-y-auto px-5 py-4 space-y-4">
          {/* Saved addresses quick-pick */}
          {user && savedAddresses.length > 0 && !searchQuery.trim() && (
            <div className="space-y-2">
              <h3 className="text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)]">
                {t.savedAddressesHeading}
              </h3>
              <div className="space-y-1.5">
                {savedAddresses.map((addr) => {
                  const matched = matchZoneForAddress(addr);
                  return (
                    <button
                      key={addr.id}
                      type="button"
                      disabled={!matched}
                      onClick={() => handlePickAddress(addr)}
                      className="flex w-full items-center justify-between gap-3 rounded-[12px] bg-[var(--bg-raised)]/80 px-3.5 py-2.5 text-start hover:opacity-90 disabled:opacity-50 cursor-pointer transition-opacity"
                    >
                      <div className="flex items-start gap-2.5 min-w-0">
                        <Home
                          className="mt-0.5 h-4 w-4 shrink-0 text-[var(--accent)]"
                          strokeWidth={1.75}
                        />
                        <div className="min-w-0">
                          <div className="text-xs font-semibold text-[var(--text-primary)] truncate">
                            {addr.label} · {addr.governorate}
                          </div>
                          <div className="text-[11px] text-[var(--text-secondary)] truncate">
                            {addr.area ? `${addr.area}, ` : ""}
                            {addr.city}
                          </div>
                        </div>
                      </div>
                      {matched && selectedZone?.id === matched.id && (
                        <Check className="h-4 w-4 shrink-0 text-[var(--accent)]" />
                      )}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {/* Zones list */}
          {zonesLoading && governorates.length === 0 ? (
            <div className="space-y-2">
              {[1, 2, 3, 4].map((idx) => (
                <div
                  key={idx}
                  className="h-14 rounded-[12px] bg-[var(--bg-raised)] animate-pulse"
                />
              ))}
            </div>
          ) : filteredZones.length === 0 ? (
            <div className="rounded-[12px] bg-[var(--bg-raised)]/60 p-8 text-center text-xs text-[var(--text-muted)]">
              {t.noAreasFound}
            </div>
          ) : (
            <div className="space-y-1.5">
              {filteredZones.map((zone) => {
                const isSelected = selectedZone?.id === zone.id;
                return (
                  <button
                    key={zone.id}
                    type="button"
                    onClick={() => {
                      selectZone(zone, { explicit: true });
                      closePicker();
                    }}
                    className={`flex w-full items-center justify-between gap-3 rounded-[12px] px-3.5 py-3 text-start cursor-pointer transition-colors ${
                      isSelected
                        ? "bg-[var(--text-primary)] text-[var(--bg-surface)]"
                        : "bg-[var(--bg-raised)]/70 text-[var(--text-primary)] hover:bg-[var(--bg-raised)]"
                    }`}
                  >
                    <div className="flex items-start gap-2.5 min-w-0">
                      <MapPin
                        className={`mt-0.5 h-4 w-4 shrink-0 ${
                          isSelected ? "text-[var(--bg-surface)]" : "text-[var(--text-muted)]"
                        }`}
                        strokeWidth={1.75}
                      />
                      <div className="min-w-0">
                        <div className="text-sm font-semibold truncate">{zone.name}</div>
                        <div
                          className={`text-xs truncate ${
                            isSelected ? "opacity-80" : "text-[var(--text-secondary)]"
                          }`}
                        >
                          {zone.governorateName}
                          {zone.homeDeliverySupported ? (
                            <>
                              {" · "}
                              <span className="font-mono-tabular" dir="ltr">
                                {formatNumber(zone.minEtaDays, 0)}–{formatNumber(zone.maxEtaDays, 0)}{" "}
                                {t.daysLabel}
                              </span>
                            </>
                          ) : (
                            ` · ${t.storePickupTitle}`
                          )}
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      {zone.homeDeliverySupported ? (
                        <span
                          className={`font-mono-tabular text-xs font-semibold ${
                            isSelected ? "text-[var(--bg-surface)]" : "text-[var(--text-secondary)]"
                          }`}
                          dir="ltr"
                        >
                          {formatPrice(zone.baseShippingFee)} {t.currency}
                        </span>
                      ) : (
                        <span
                          className={`text-[11px] font-medium ${
                            isSelected ? "text-[var(--bg-surface)]" : "text-[var(--text-muted)]"
                          }`}
                        >
                          {locale === "ar" ? "استلام فقط" : "Pickup only"}
                        </span>
                      )}
                      {isSelected && <Check className="h-4 w-4" />}
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
