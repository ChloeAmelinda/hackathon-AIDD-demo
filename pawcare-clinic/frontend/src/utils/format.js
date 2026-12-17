const vndNumberFormatter = new Intl.NumberFormat("vi-VN");

export const KENNEL_PRICE_PER_NIGHT = {
  SMALL: 200000,
  LARGE: 250000,
};

export function formatVnd(value) {
  const amount = Number(value ?? 0);
  if (!Number.isFinite(amount)) {
    return "0 ₫";
  }
  return `${vndNumberFormatter.format(Math.round(amount))} ₫`;
}

export function getStatusBadgeClass(status) {
  switch (status) {
    case "BOOKED":
      return "badge badge-booked";
    case "CANCELLED":
      return "badge badge-cancelled";
    case "COMPLETED":
      return "badge badge-completed";
    default:
      return "badge";
  }
}

export function getKennelBadgeClass(kennelType) {
  return kennelType === "LARGE" ? "kennel-pill kennel-large" : "kennel-pill kennel-small";
}
