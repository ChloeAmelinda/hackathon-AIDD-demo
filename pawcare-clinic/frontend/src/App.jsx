import { useCallback, useEffect, useState } from "react";
import {
  cancelStay,
  createStay,
  fetchDailyReport,
  fetchHealth,
  fetchStays,
} from "./api/pawcareApi.js";
import CompleteModal from "./components/CompleteModal.jsx";
import DailyReportCard from "./components/DailyReportCard.jsx";
import HistoryModal from "./components/HistoryModal.jsx";
import RescheduleModal from "./components/RescheduleModal.jsx";
import {
  formatVnd,
  getKennelBadgeClass,
  getStatusBadgeClass,
  KENNEL_PRICE_PER_NIGHT,
} from "./utils/format.js";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

const DEFAULT_REPORT_DATE = "2026-12-26";

export default function App() {
  const [today, setToday] = useState("...");
  const [banner, setBanner] = useState(null);

  // Create form state
  const [form, setForm] = useState(INITIAL_FORM);
  const [creating, setCreating] = useState(false);

  // Stays & filters state
  const [stays, setStays] = useState([]);
  const [staysLoading, setStaysLoading] = useState(true);
  const [staysError, setStaysError] = useState(null);
  const [petNameFilter, setPetNameFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [appliedFilters, setAppliedFilters] = useState({ petName: "", status: "" });

  // Row-level mutation lock
  const [cancellingId, setCancellingId] = useState(null);

  // Active modals
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [historyTarget, setHistoryTarget] = useState(null);
  const [completeTarget, setCompleteTarget] = useState(null);

  // Daily report state
  const [reportDate, setReportDate] = useState(DEFAULT_REPORT_DATE);
  const [activeReportDate, setActiveReportDate] = useState(DEFAULT_REPORT_DATE);
  const [report, setReport] = useState(null);
  const [reportLoading, setReportLoading] = useState(true);
  const [reportError, setReportError] = useState(null);

  const loadStays = useCallback(async (filters) => {
    setStaysLoading(true);
    setStaysError(null);
    try {
      const data = await fetchStays(filters);
      setStays(Array.isArray(data) ? data : []);
    } catch (err) {
      setStaysError(err.message || "Không thể tải danh sách đơn lưu trú.");
    } finally {
      setStaysLoading(false);
    }
  }, []);

  const loadReport = useCallback(async (targetDate) => {
    if (!targetDate) {
      setReportError("Vui lòng chọn ngày để xem báo cáo.");
      return;
    }
    setReportLoading(true);
    setReportError(null);
    try {
      const data = await fetchDailyReport(targetDate);
      setReport(data);
      setActiveReportDate(targetDate);
    } catch (err) {
      setReportError(err.message || "Không thể tải báo cáo ngày.");
    } finally {
      setReportLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;

    async function bootstrap() {
      const [healthRes, staysRes, reportRes] = await Promise.allSettled([
        fetchHealth(),
        fetchStays({}),
        fetchDailyReport(DEFAULT_REPORT_DATE),
      ]);

      if (!active) return;

      if (healthRes.status === "fulfilled") {
        setToday(healthRes.value?.today || "2026-12-20");
      } else {
        setToday("2026-12-20");
        setBanner({
          type: "err",
          text: healthRes.reason?.message || "Chưa kết nối được Backend tại cổng 8080.",
        });
      }

      if (staysRes.status === "fulfilled") {
        setStays(Array.isArray(staysRes.value) ? staysRes.value : []);
        setStaysError(null);
      } else {
        setStaysError(staysRes.reason?.message || "Không thể tải danh sách đơn lưu trú.");
      }
      setStaysLoading(false);

      if (reportRes.status === "fulfilled") {
        setReport(reportRes.value);
        setReportError(null);
      } else {
        setReportError(reportRes.reason?.message || "Không thể tải báo cáo ngày.");
      }
      setReportLoading(false);
    }

    bootstrap();

    return () => {
      active = false;
    };
  }, []);

  const refreshData = useCallback(
    async (filtersOverride) => {
      const filtersToUse = filtersOverride ?? appliedFilters;
      await Promise.all([
        loadStays(filtersToUse),
        activeReportDate ? loadReport(activeReportDate) : Promise.resolve(),
      ]);
    },
    [activeReportDate, appliedFilters, loadReport, loadStays]
  );

  async function handleCreateSubmit(event) {
    event.preventDefault();
    if (creating) return;

    setCreating(true);
    setBanner(null);

    try {
      const created = await createStay(form);
      setForm(INITIAL_FORM);
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} cho ${created.petName} (${created.kennelType}, nhận ngày ${created.checkInDate}, ${created.nights} đêm — ${formatVnd(created.totalPrice)}).`,
      });
      await refreshData();
    } catch (err) {
      setBanner({
        type: "err",
        text: err.message || "Tạo đơn lưu trú thất bại.",
      });
    } finally {
      setCreating(false);
    }
  }

  async function handleFilterSubmit(event) {
    event.preventDefault();
    const nextFilters = {
      petName: petNameFilter.trim(),
      status: statusFilter,
    };
    setAppliedFilters(nextFilters);
    await loadStays(nextFilters);
  }

  async function handleResetFilters() {
    const emptyFilters = { petName: "", status: "" };
    setPetNameFilter("");
    setStatusFilter("");
    setAppliedFilters(emptyFilters);
    await loadStays(emptyFilters);
  }

  async function handleCancelStay(stay) {
    if (cancellingId !== null) return;

    setCancellingId(stay.id);
    setBanner(null);

    try {
      const updated = await cancelStay(stay.id);
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${updated.id} (${updated.petName}, ngày nhận ${updated.checkInDate}).`,
      });
      await refreshData();
    } catch (err) {
      setBanner({
        type: "err",
        text: err.message || `Không thể huỷ đơn #${stay.id}.`,
      });
    } finally {
      setCancellingId(null);
    }
  }

  async function handleRescheduleSuccess(response) {
    const updatedStay = response?.stay;
    const fee = response?.fee ?? 0;
    if (updatedStay) {
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${updatedStay.id} (${updatedStay.petName}) sang ngày ${updatedStay.checkInDate}. Phí đổi lịch: ${formatVnd(fee)}.`,
      });
    }
    await refreshData();
  }

  async function handleCompleteSuccess(completed) {
    const loyaltyPart = completed.loyaltyCode ? ` (${completed.loyaltyCode})` : "";
    setBanner({
      type: "ok",
      text: `Đã hoàn tất đơn #${completed.id} (${completed.petName}). Giảm giá: ${formatVnd(completed.discount)}${loyaltyPart} · Thực thu: ${formatVnd(completed.finalAmount)}.`,
    });
    await refreshData();
  }

  const parsedNights = Number(form.nights);
  const estimatedPrice =
    Number.isFinite(parsedNights) && parsedNights > 0
      ? (KENNEL_PRICE_PER_NIGHT[form.kennelType] || 0) * parsedNights
      : 0;

  const hasActiveFilter = Boolean(appliedFilters.petName || appliedFilters.status);

  return (
    <main className="page-shell">
      <header className="page-header">
        <div>
          <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
          <div className="meta">
            Ngày hệ thống (TODAY): <strong>{today}</strong>
          </div>
        </div>
      </header>

      {banner && (
        <div
          className={`banner ${banner.type}`}
          role={banner.type === "err" ? "alert" : "status"}
          aria-live="polite"
        >
          <span>{banner.text}</span>
          <button
            type="button"
            className="banner-close"
            aria-label="Đóng thông báo"
            onClick={() => setBanner(null)}
          >
            ✕
          </button>
        </div>
      )}

      <section className="card" aria-labelledby="create-stay-heading">
        <div className="card-header-row">
          <h3 id="create-stay-heading">Tạo đơn lưu trú mới</h3>
          <span className="estimate-chip">
            Tạm tính: <strong>{formatVnd(estimatedPrice)}</strong>
          </span>
        </div>

        <form className="form-grid" onSubmit={handleCreateSubmit}>
          <div className="field">
            <label htmlFor="create-pet-name">Tên thú cưng</label>
            <input
              id="create-pet-name"
              placeholder="Ví dụ: Milo"
              value={form.petName}
              onChange={(e) => setForm({ ...form, petName: e.target.value })}
              maxLength={100}
              disabled={creating}
              required
            />
          </div>

          <div className="field">
            <label htmlFor="create-owner-name">Tên chủ nuôi</label>
            <input
              id="create-owner-name"
              placeholder="Ví dụ: Nguyen An"
              value={form.ownerName}
              onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
              maxLength={100}
              disabled={creating}
              required
            />
          </div>

          <div className="field">
            <label htmlFor="create-kennel-type">Loại chuồng</label>
            <select
              id="create-kennel-type"
              value={form.kennelType}
              onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
              disabled={creating}
            >
              <option value="SMALL">Chuồng SMALL (200.000 ₫/đêm)</option>
              <option value="LARGE">Chuồng LARGE (250.000 ₫/đêm)</option>
            </select>
          </div>

          <div className="field">
            <label htmlFor="create-checkin-date">Ngày nhận chuồng</label>
            <input
              id="create-checkin-date"
              type="date"
              value={form.checkInDate}
              onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
              disabled={creating}
              required
            />
          </div>

          <div className="field">
            <label htmlFor="create-nights">Số đêm (1–30)</label>
            <input
              id="create-nights"
              type="number"
              min="1"
              max="30"
              step="1"
              value={form.nights}
              onChange={(e) => setForm({ ...form, nights: e.target.value })}
              disabled={creating}
              required
            />
          </div>

          <div className="field field-submit">
            <button type="submit" disabled={creating}>
              {creating ? "Đang đặt lịch..." : "Đặt lịch"}
            </button>
          </div>
        </form>
      </section>

      <section className="card" aria-labelledby="stays-list-heading">
        <div className="card-header-row">
          <h3 id="stays-list-heading">
            Danh sách đơn lưu trú{" "}
            <span className="count-pill">{stays.length} đơn</span>
          </h3>
        </div>

        <form className="filter-row" onSubmit={handleFilterSubmit}>
          <input
            aria-label="Tìm theo tên thú cưng"
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select
            aria-label="Lọc theo trạng thái"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="submit" disabled={staysLoading}>
            Lọc
          </button>
          <button
            type="button"
            className="secondary"
            disabled={staysLoading && !hasActiveFilter}
            onClick={handleResetFilters}
          >
            Đặt lại
          </button>
        </form>

        {staysError && (
          <div className="inline-alert err" role="alert">
            <div className="alert-row">
              <span>{staysError}</span>
              <button
                type="button"
                className="secondary btn-sm"
                onClick={() => loadStays(appliedFilters)}
              >
                Thử lại
              </button>
            </div>
          </div>
        )}

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Thú cưng</th>
                <th>Chủ nuôi</th>
                <th>Chuồng</th>
                <th>Ngày nhận</th>
                <th>Số đêm</th>
                <th className="num-cell">Tổng tiền</th>
                <th className="num-cell">Phí đổi</th>
                <th>Lần đổi</th>
                <th>Giảm giá / Thực thu</th>
                <th>Trạng thái</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {staysLoading && stays.length === 0 ? (
                <tr>
                  <td colSpan="12" className="empty-cell">
                    Đang tải danh sách đơn lưu trú...
                  </td>
                </tr>
              ) : stays.length === 0 ? (
                <tr>
                  <td colSpan="12" className="empty-cell">
                    {hasActiveFilter
                      ? "Không tìm thấy đơn lưu trú nào khớp với bộ lọc hiện tại."
                      : "Chưa có đơn lưu trú nào trong hệ thống."}
                  </td>
                </tr>
              ) : (
                stays.map((stay) => {
                  const isBooked = stay.status === "BOOKED";
                  const isCompleted = stay.status === "COMPLETED";
                  const isCancelling = cancellingId === stay.id;
                  const computedFinalAmount =
                    stay.finalAmount ??
                    Number(stay.totalPrice || 0) +
                      Number(stay.totalFee || 0) -
                      Number(stay.discount || 0);

                  return (
                    <tr key={stay.id}>
                      <td className="id-cell">#{stay.id}</td>
                      <td className="pet-cell">{stay.petName}</td>
                      <td>{stay.ownerName}</td>
                      <td>
                        <span className={getKennelBadgeClass(stay.kennelType)}>
                          {stay.kennelType}
                        </span>
                      </td>
                      <td className="nowrap-cell">{stay.checkInDate}</td>
                      <td className="num-cell">{stay.nights}</td>
                      <td className="num-cell nowrap-cell">{formatVnd(stay.totalPrice)}</td>
                      <td className="num-cell nowrap-cell">{formatVnd(stay.totalFee || 0)}</td>
                      <td className="center-cell">{stay.rescheduleCount || 0}/2</td>
                      <td className="settlement-cell">
                        {isCompleted ? (
                          <div className="settlement-stack">
                            <div className="settlement-discount">
                              Giảm: {formatVnd(stay.discount || 0)}
                              {stay.loyaltyCode && (
                                <span className="loyalty-tag">{stay.loyaltyCode}</span>
                              )}
                            </div>
                            <div className="settlement-final">
                              Thực thu: <strong>{formatVnd(computedFinalAmount)}</strong>
                            </div>
                          </div>
                        ) : (
                          <span className="muted-dash">—</span>
                        )}
                      </td>
                      <td>
                        <span className={getStatusBadgeClass(stay.status)}>
                          {stay.status}
                        </span>
                      </td>
                      <td>
                        <div className="action-group">
                          {isBooked && (
                            <>
                              <button
                                type="button"
                                className="btn-sm btn-outline"
                                disabled={isCancelling}
                                onClick={() => setRescheduleTarget(stay)}
                              >
                                Đổi lịch
                              </button>
                              <button
                                type="button"
                                className="btn-sm btn-success"
                                disabled={isCancelling}
                                onClick={() => setCompleteTarget(stay)}
                              >
                                Hoàn tất
                              </button>
                              <button
                                type="button"
                                className="btn-sm btn-danger"
                                disabled={cancellingId !== null}
                                onClick={() => handleCancelStay(stay)}
                              >
                                {isCancelling ? "Đang huỷ..." : "Huỷ"}
                              </button>
                            </>
                          )}
                          <button
                            type="button"
                            className="btn-sm secondary"
                            onClick={() => setHistoryTarget(stay)}
                          >
                            Lịch sử
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </section>

      <DailyReportCard
        reportDate={reportDate}
        onReportDateChange={setReportDate}
        report={report}
        loading={reportLoading}
        error={reportError}
        onFetchReport={loadReport}
      />

      {rescheduleTarget && (
        <RescheduleModal
          stay={rescheduleTarget}
          today={today}
          onClose={() => setRescheduleTarget(null)}
          onSuccess={handleRescheduleSuccess}
        />
      )}

      {historyTarget && (
        <HistoryModal
          stay={historyTarget}
          onClose={() => setHistoryTarget(null)}
        />
      )}

      {completeTarget && (
        <CompleteModal
          stay={completeTarget}
          onClose={() => setCompleteTarget(null)}
          onSuccess={handleCompleteSuccess}
        />
      )}
    </main>
  );
}
