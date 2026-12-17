import { useEffect, useRef, useState } from "react";
import { rescheduleStay } from "../api/pawcareApi.js";
import { formatVnd, getKennelBadgeClass } from "../utils/format.js";

export default function RescheduleModal({ stay, today, onClose, onSuccess }) {
  const [currentStay, setCurrentStay] = useState(stay);
  const [newDate, setNewDate] = useState(stay.checkInDate || "");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);
  const [result, setResult] = useState(null);
  const dateInputRef = useRef(null);

  useEffect(() => {
    dateInputRef.current?.focus();
  }, []);

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape" && !submitting) {
        onClose();
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onClose, submitting]);

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) return;

    setSubmitting(true);
    setError(null);

    try {
      const response = await rescheduleStay(currentStay.id, newDate);
      const updatedStay = response.stay || currentStay;
      setCurrentStay(updatedStay);
      setNewDate(updatedStay.checkInDate || newDate);
      setResult({
        fee: response.fee ?? 0,
        history: Array.isArray(response.history) ? response.history : [],
      });
      await onSuccess(response);
    } catch (err) {
      setError(err.message || "Đổi lịch thất bại.");
    } finally {
      setSubmitting(false);
    }
  }

  const rescheduleCount = currentStay.rescheduleCount ?? 0;

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onClick={(event) => {
        if (event.target === event.currentTarget && !submitting) {
          onClose();
        }
      }}
    >
      <div
        className="modal modal-lg"
        role="dialog"
        aria-modal="true"
        aria-labelledby="reschedule-modal-title"
      >
        <div className="modal-header">
          <div>
            <h3 id="reschedule-modal-title">
              Đổi lịch lưu trú — Đơn #{currentStay.id}
            </h3>
            <p className="modal-subtitle">
              <strong>{currentStay.petName}</strong> · Chủ: {currentStay.ownerName} ·{" "}
              <span className={getKennelBadgeClass(currentStay.kennelType)}>
                {currentStay.kennelType}
              </span>
            </p>
          </div>
          <button
            type="button"
            className="icon-close-btn"
            aria-label="Đóng hộp thoại đổi lịch"
            disabled={submitting}
            onClick={onClose}
          >
            ✕
          </button>
        </div>

        <div className="modal-body">
          <div className="summary-strip">
            <div className="summary-item">
              <span className="summary-label">Ngày nhận hiện tại</span>
              <strong>{currentStay.checkInDate}</strong>
            </div>
            <div className="summary-item">
              <span className="summary-label">Số lượt đã đổi</span>
              <strong className={rescheduleCount >= 2 ? "text-danger" : ""}>
                {rescheduleCount} / 2
              </strong>
            </div>
            <div className="summary-item">
              <span className="summary-label">Tiền lưu trú gốc</span>
              <strong>{formatVnd(currentStay.totalPrice)}</strong>
            </div>
            <div className="summary-item">
              <span className="summary-label">Tổng phí đổi tích luỹ</span>
              <strong>{formatVnd(currentStay.totalFee)}</strong>
            </div>
          </div>

          <p className="policy-note">
            Chính sách phí (tính theo ngày hệ thống {today}): báo trước ≥ 3 ngày miễn phí (0%),
            1–2 ngày thu 15%, đổi trong ngày thu 30%. Tối đa 2 lượt đổi/đơn.
          </p>

          {rescheduleCount >= 2 && (
            <div className="inline-alert warn" role="status">
              Đơn này đã sử dụng hết 2/2 lượt đổi lịch. Nếu tiếp tục xác nhận, hệ thống sẽ từ chối theo quy định.
            </div>
          )}

          {error && (
            <div className="inline-alert err" role="alert">
              {error}
            </div>
          )}

          <form className="modal-form" onSubmit={handleSubmit}>
            <div className="field">
              <label htmlFor="reschedule-new-date">Ngày nhận chuồng mới</label>
              <input
                ref={dateInputRef}
                id="reschedule-new-date"
                type="date"
                value={newDate}
                onChange={(event) => setNewDate(event.target.value)}
                disabled={submitting}
                required
              />
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="secondary"
                disabled={submitting}
                onClick={onClose}
              >
                Đóng
              </button>
              <button type="submit" disabled={submitting}>
                {submitting ? "Đang xử lý..." : "Xác nhận đổi lịch"}
              </button>
            </div>
          </form>

          {result && (
            <div className="reschedule-result">
              <div className="inline-alert ok" role="status">
                Đổi lịch thành công sang ngày <strong>{currentStay.checkInDate}</strong>. Phí đổi lịch vừa tính:{" "}
                <strong>{formatVnd(result.fee)}</strong>.
              </div>

              <h4 className="section-mini-title">
                Lịch sử đổi lịch của đơn #{currentStay.id} ({result.history.length} lượt)
              </h4>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Lượt</th>
                      <th>Ngày cũ</th>
                      <th>Ngày mới</th>
                      <th>Số ngày báo trước</th>
                      <th>Phí đổi</th>
                      <th>Ngày thực hiện</th>
                    </tr>
                  </thead>
                  <tbody>
                    {result.history.map((log, index) => (
                      <tr key={log.id ?? `${log.oldDate}-${log.newDate}-${index}`}>
                        <td>#{index + 1}</td>
                        <td>{log.oldDate}</td>
                        <td>{log.newDate}</td>
                        <td>{log.daysBefore} ngày</td>
                        <td className="num-cell">{formatVnd(log.fee)}</td>
                        <td>{log.rescheduledAt}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
