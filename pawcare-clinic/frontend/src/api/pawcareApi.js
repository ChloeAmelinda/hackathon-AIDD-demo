async function requestJson(url, options = {}) {
  const { headers, ...restOptions } = options;

  let response;
  try {
    response = await fetch(url, {
      ...restOptions,
      headers: {
        Accept: "application/json",
        ...(restOptions.body ? { "Content-Type": "application/json" } : {}),
        ...headers,
      },
    });
  } catch {
    throw new Error("Không thể kết nối tới máy chủ Backend. Vui lòng kiểm tra dịch vụ cổng 8080.");
  }

  const contentType = response.headers.get("content-type") || "";
  let data = null;

  if (contentType.includes("application/json")) {
    try {
      data = await response.json();
    } catch {
      data = null;
    }
  } else {
    const text = await response.text();
    if (text) {
      try {
        data = JSON.parse(text);
      } catch {
        data = { error: text };
      }
    }
  }

  if (!response.ok) {
    const message =
      (data && typeof data.error === "string" && data.error.trim()) ||
      `Yêu cầu thất bại (HTTP ${response.status}).`;
    const err = new Error(message);
    err.status = response.status;
    throw err;
  }

  return data;
}

export function fetchHealth() {
  return requestJson("/api/health");
}

export function fetchStays({ petName = "", status = "" } = {}) {
  const params = new URLSearchParams();
  if (petName && petName.trim()) {
    params.set("petName", petName.trim());
  }
  if (status) {
    params.set("status", status);
  }
  const query = params.toString();
  return requestJson(query ? `/api/stays?${query}` : "/api/stays");
}

export function createStay({ petName, ownerName, kennelType, checkInDate, nights }) {
  return requestJson("/api/stays", {
    method: "POST",
    body: JSON.stringify({
      petName,
      ownerName,
      kennelType,
      checkInDate,
      nights: Number(nights),
    }),
  });
}

export function cancelStay(id) {
  return requestJson(`/api/stays/${id}/cancel`, {
    method: "POST",
  });
}

export function rescheduleStay(id, newDate) {
  return requestJson(`/api/stays/${id}/reschedule`, {
    method: "POST",
    body: JSON.stringify({ newDate }),
  });
}

export function fetchRescheduleLogs(id) {
  return requestJson(`/api/stays/${id}/reschedule-logs`);
}

export function completeStay(id, loyaltyCode = "") {
  return requestJson(`/api/stays/${id}/complete`, {
    method: "POST",
    body: JSON.stringify({ loyaltyCode }),
  });
}

export function fetchDailyReport(date) {
  const params = new URLSearchParams();
  if (date) {
    params.set("date", date);
  }
  return requestJson(`/api/reports/daily?${params.toString()}`);
}
