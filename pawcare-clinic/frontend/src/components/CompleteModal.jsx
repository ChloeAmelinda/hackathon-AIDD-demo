import { useEffect, useRef, useState } from "react";
import { completeStay } from "../api/pawcareApi.js";
import { formatVnd, getKennelBadgeClass } from "../utils/format.js";

export default function CompleteModal({ stay, onClose, onSuccess }) {
  const [loyaltyCode, setLoyaltyCode] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);
  const codeInputRef = useRef(null);

  useEffect(() => {
    codeInputRef.current?.focus();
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

  const basePrice = Number(stay.totalPrice ?? 0);
  const rescheduleFee = Number(stay.totalFee ?? 0);
  const subtotalBeforeDiscount = basePrice + rescheduleFee;

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) return;

    setSubmitting(true);
    setError(null);

    try {
      const completedStay = await completeStay(stay.id, loyaltyCode);
      await onSuccess(completedStay);
      onClose();
    } catch (err) {
      setError(err.message || "Hoàn tất đơn thất bại.");
    } finally {
      setSubmitting(false);
    }
  }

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
        className="modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="complete-modal-title"
      >
        <div className="modal-header">
          <div>
            <h3 id="complete-modal-title">
              Hoàn tất lưu trú — Đơn #{stay.id}
            </h3>
            <p className="modal-subtitle">
              <strong>{stay.petName}</strong> · Chủ: {stay.ownerName} ·{" "}
              <span className={getKennelBadgeClass(stay.kennelType)}>
                {stay.kennelType}
              </span>{" "}
              · {stay.nights} đêm ({stay.checkInDate})
            </p>
          </div>
          <button
            type="button"
            className="icon-close-btn"
            aria-label="Đóng hộp thoại hoàn tất đơn"
            disabled={submitting}
            onClick={onClose}
          >
            ✕
          </button>
        </div>

        <div className="modal-body">
          <div className="fee-breakdown">
            <div className="fee-row">
              <span>Tiền lưu trú gốc ({stay.nights} đêm)</span>
              <strong>{formatVnd(basePrice)}</strong>
            </div>
            <div className="fee-row">
              <span>Tổng phí đổi lịch ({stay.rescheduleCount ?? 0} lần)</span>
              <strong>{formatVnd(rescheduleFee)}</strong>
            </div>
            <div className="fee-row fee-row-total">
              <span>Tạm tính trước giảm giá</span>
              <strong>{formatVnd(subtotalBeforeDiscount)}</strong>
            </div>
          </div>

          {error && (
            <div className="inline-alert err" role="alert">
              {error}
            </div>
          )}

          <form className="modal-form" onSubmit={handleSubmit}>
            <div className="field">
              <label htmlFor="complete-loyalty-code">Mã ưu đãi (tuỳ chọn)</label>
              <input
                ref={codeInputRef}
                id="complete-loyalty-code"
                type="text"
                placeholder="PAW10 — giảm 10%, tối đa 100.000đ cho >= 2 đêm"
                value={loyaltyCode}
                onChange={(event) => setLoyaltyCode(event.target.value)}
                disabled={submitting}
                autoComplete="off"
              />
              <span className="field-hint">
                {stay.nights >= 2
                  ? "Đơn đủ điều kiện (≥ 2 đêm) để áp dụng mã PAW10 (giảm 10% giá gốc, tối đa 100.000 ₫). Để trống nếu không dùng mã."
                  : "Lưu ý: Đơn này chỉ có 1 đêm nên không đủ điều kiện áp dụng mã PAW10. Để trống để hoàn tất không giảm giá."}
              </span>
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="secondary"
                disabled={submitting}
                onClick={onClose}
              >
                Huỷ bỏ
              </button>
              <button type="submit" className="btn-success" disabled={submitting}>
                {submitting ? "Đang hoàn tất..." : "Xác nhận hoàn tất"}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}
