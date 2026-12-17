import { useCallback, useEffect, useRef, useState } from "react";
import { fetchRescheduleLogs } from "../api/pawcareApi.js";
import { formatVnd, getStatusBadgeClass } from "../utils/format.js";

export default function HistoryModal({ stay, onClose }) {
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const closeBtnRef = useRef(null);

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchRescheduleLogs(stay.id);
      setLogs(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || "Không thể tải lịch sử đổi lịch.");
    } finally {
      setLoading(false);
    }
  }, [stay.id]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);

    fetchRescheduleLogs(stay.id)
      .then((data) => {
        if (!active) return;
        setLogs(Array.isArray(data) ? data : []);
      })
      .catch((err) => {
        if (!active) return;
        setError(err.message || "Không thể tải lịch sử đổi lịch.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [stay.id]);

  useEffect(() => {
    closeBtnRef.current?.focus();
  }, []);

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape") {
        onClose();
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onClose]);

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        className="modal modal-lg"
        role="dialog"
        aria-modal="true"
        aria-labelledby="history-modal-title"
      >
        <div className="modal-header">
          <div>
            <h3 id="history-modal-title">
              Lịch sử đổi lịch — Đơn #{stay.id}
            </h3>
            <p className="modal-subtitle">
              <strong>{stay.petName}</strong> · Chủ: {stay.ownerName} ·{" "}
              <span className={getStatusBadgeClass(stay.status)}>{stay.status}</span>
            </p>
          </div>
          <button
            ref={closeBtnRef}
            type="button"
            className="icon-close-btn"
            aria-label="Đóng hộp thoại lịch sử đổi lịch"
            onClick={onClose}
          >
            ✕
          </button>
        </div>

        <div className="modal-body">
          {loading ? (
            <div className="state-box">Đang tải lịch sử đổi lịch từ cơ sở dữ liệu...</div>
          ) : error ? (
            <div className="inline-alert err" role="alert">
              <div className="alert-row">
                <span>{error}</span>
                <button type="button" className="secondary btn-sm" onClick={loadLogs}>
                  Thử lại
                </button>
              </div>
            </div>
          ) : logs.length === 0 ? (
            <div className="state-box">
              Đơn #{stay.id} ({stay.petName}) chưa có lịch sử đổi lịch nào.
            </div>
          ) : (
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
                  {logs.map((log, index) => (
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
          )}

          <div className="modal-actions">
            <button type="button" className="secondary" onClick={onClose}>
              Đóng
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
