"use client";

import React, { useEffect, useRef, useState } from "react";
import { MapPin, Plus, Trash2, Check } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import {
  GovernorateWithZones,
  UserAddress,
  extractErrorMessage,
  zyntroApi,
} from "@/lib/api";

interface Props {
  onAddressesChanged?: (addresses: UserAddress[]) => void;
  defaultOpenForm?: boolean;
}

export function AddressBookSection({ onAddressesChanged, defaultOpenForm = false }: Props) {
  const { t, locale, user } = useApp();
  const [addresses, setAddresses] = useState<UserAddress[]>([]);
  const [govs, setGovs] = useState<GovernorateWithZones[]>([]);
  const [formOpen, setFormOpen] = useState(defaultOpenForm);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [label, setLabel] = useState("Home");
  const [recipientName, setRecipientName] = useState(user?.fullName ?? "");
  const [phone, setPhone] = useState(user?.phone ?? "");
  const [selectedGovCode, setSelectedGovCode] = useState("");
  const [selectedZoneId, setSelectedZoneId] = useState("");
  const [streetAddress, setStreetAddress] = useState("");
  const [buildingFloorApt, setBuildingFloorApt] = useState("");

  const onAddressesChangedRef = useRef(onAddressesChanged);
  onAddressesChangedRef.current = onAddressesChanged;

  useEffect(() => {
    Promise.all([zyntroApi.listAddresses(), zyntroApi.getDeliveryZones(locale)])
      .then(([addrRes, zoneRes]) => {
        const list = addrRes.data ?? [];
        setAddresses(list);
        onAddressesChangedRef.current?.(list);
        const govList = zoneRes.data?.governorates ?? [];
        setGovs(govList);
        if (govList.length > 0) {
          setSelectedGovCode((prev) => prev || govList[0].code);
          if (govList[0].zones.length > 0) {
            setSelectedZoneId((prev) => prev || govList[0].zones[0].id);
          }
        }
      })
      .catch(() => {});
  }, [locale]);

  const currentGov = govs.find((g) => g.code === selectedGovCode) ?? govs[0];
  const currentZones = currentGov?.zones ?? [];

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const zone = currentZones.find((z) => z.id === selectedZoneId);
    if (!zone || !currentGov) {
      setError("Please select a delivery zone.");
      return;
    }
    setSaving(true);
    try {
      const res = await zyntroApi.createAddress({
        label: label.trim() || "Home",
        recipientName: recipientName.trim(),
        phone: phone.trim(),
        governorate: currentGov.name,
        governorateCode: currentGov.code,
        zoneId: zone.id,
        city: currentGov.name,
        area: zone.name,
        streetAddress: streetAddress.trim(),
        buildingFloorApt: buildingFloorApt.trim() || null,
        isDefault: addresses.length === 0,
      });
      if (res.data) {
        const nextList = [res.data, ...addresses];
        setAddresses(nextList);
        onAddressesChanged?.(nextList);
        setStreetAddress("");
        setBuildingFloorApt("");
        setFormOpen(false);
      }
    } catch (err) {
      setError(extractErrorMessage(err, "Unable to save address."));
    } finally {
      setSaving(false);
    }
  };

  const handleSetDefault = async (id: string) => {
    try {
      await zyntroApi.setDefaultAddress(id);
      const next = addresses.map((a) => ({ ...a, isDefault: a.id === id }));
      setAddresses(next);
      onAddressesChanged?.(next);
    } catch (err) {
      setError(extractErrorMessage(err, "Unable to update default address."));
    }
  };

  const handleDelete = async (id: string) => {
    try {
      await zyntroApi.deleteAddress(id);
      const next = addresses.filter((a) => a.id !== id);
      setAddresses(next);
      onAddressesChanged?.(next);
    } catch (err) {
      setError(extractErrorMessage(err, "Unable to delete address."));
    }
  };

  const fieldCls =
    "h-10 w-full rounded-[10px] bg-[var(--bg-canvas)] px-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--accent)]";

  return (
    <div className="space-y-4 rounded-[16px] bg-[var(--bg-surface)] p-5">
      <div className="flex items-center justify-between gap-2">
        <h2 className="inline-flex items-center gap-2 text-base font-bold">
          <MapPin className="h-4 w-4 text-[var(--accent)]" />
          {t.addressesTitle}
        </h2>
        {!formOpen && (
          <Button size="sm" variant="secondary" onClick={() => setFormOpen(true)}>
            <Plus className="h-3.5 w-3.5 me-1" />
            {t.addressesAddNew}
          </Button>
        )}
      </div>

      {error && <p className="text-xs text-[var(--negative)]">{error}</p>}

      {addresses.length === 0 && !formOpen && (
        <p className="text-xs text-[var(--text-secondary)]">{t.addressesEmpty}</p>
      )}

      <div className="space-y-2.5">
        {addresses.map((addr) => (
          <div
            key={addr.id}
            className="flex flex-wrap items-start justify-between gap-3 rounded-[12px] bg-[var(--bg-raised)] p-3.5 text-sm"
          >
            <div className="min-w-0 flex-1 space-y-0.5">
              <div className="flex items-center gap-2">
                <span className="font-semibold">{addr.label}</span>
                {addr.isDefault && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-[var(--accent)] px-2 py-0.5 text-[10px] font-bold text-white">
                    <Check className="h-3 w-3" />
                    {t.addressesDefaultBadge}
                  </span>
                )}
              </div>
              <p className="text-xs text-[var(--text-secondary)]">
                {addr.recipientName} · <span dir="ltr">{addr.phone}</span>
              </p>
              <p className="text-xs text-[var(--text-secondary)]">
                {addr.governorate}
                {addr.area ? `, ${addr.area}` : ""} — {addr.streetAddress}
                {addr.buildingFloorApt ? ` (${addr.buildingFloorApt})` : ""}
              </p>
            </div>
            <div className="flex items-center gap-2">
              {!addr.isDefault && (
                <button
                  type="button"
                  onClick={() => void handleSetDefault(addr.id)}
                  className="text-xs font-semibold text-[var(--accent)] hover:underline cursor-pointer"
                >
                  {t.addressesSetDefault}
                </button>
              )}
              <button
                type="button"
                onClick={() => void handleDelete(addr.id)}
                aria-label={t.addressesDeleteAction}
                className="flex h-8 w-8 items-center justify-center rounded-[8px] text-[var(--text-muted)] hover:text-[var(--negative)] cursor-pointer"
              >
                <Trash2 className="h-4 w-4" />
              </button>
            </div>
          </div>
        ))}
      </div>

      {formOpen && (
        <form onSubmit={handleSave} className="space-y-3 rounded-[12px] bg-[var(--bg-raised)] p-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <input
              required
              value={label}
              onChange={(e) => setLabel(e.target.value)}
              placeholder={t.addressesLabelField}
              className={fieldCls}
            />
            <input
              required
              value={recipientName}
              onChange={(e) => setRecipientName(e.target.value)}
              placeholder={t.addressesRecipientField}
              className={fieldCls}
            />
            <input
              required
              type="tel"
              dir="ltr"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="+2010XXXXXXXX"
              className={fieldCls}
            />
            <select
              value={selectedGovCode}
              onChange={(e) => {
                const code = e.target.value;
                setSelectedGovCode(code);
                const g = govs.find((item) => item.code === code);
                setSelectedZoneId(g?.zones[0]?.id ?? "");
              }}
              className={fieldCls}
            >
              {govs.map((g) => (
                <option key={g.code} value={g.code}>
                  {g.name}
                </option>
              ))}
            </select>
            <select
              value={selectedZoneId}
              onChange={(e) => setSelectedZoneId(e.target.value)}
              className={fieldCls}
            >
              {currentZones.map((z) => (
                <option key={z.id} value={z.id}>
                  {z.name}
                </option>
              ))}
            </select>
            <input
              value={buildingFloorApt}
              onChange={(e) => setBuildingFloorApt(e.target.value)}
              placeholder={t.addressesBuildingField}
              className={fieldCls}
            />
          </div>
          <input
            required
            value={streetAddress}
            onChange={(e) => setStreetAddress(e.target.value)}
            placeholder={t.addressesStreetField}
            className={fieldCls}
          />
          <div className="flex gap-2">
            <Button type="submit" size="md" disabled={saving}>
              {t.addressesSaveAction}
            </Button>
            <Button type="button" size="md" variant="secondary" onClick={() => setFormOpen(false)}>
              {t.addressesCancelAction}
            </Button>
          </div>
        </form>
      )}
    </div>
  );
}
