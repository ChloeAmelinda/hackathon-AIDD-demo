import { formatVnd } from "../utils/format.js";

function CapacityItem({ label, stats }) {
  const used = Number(stats?.used ?? 0);
  const total = Number(stats?.total ?? 4);
  const available = Number(stats?.available ?? Math.max(0, total - used));
  const isFull = used >= total || available <= 0;
  const percent = total > 0 ? Math.min(100, Math.round((used / total) * 100)) : 0;

  return (
    <div className={`capacity-box ${isFull ? "capacity-full" : ""}`}>
      <div className="capacity-top">
        <span className="capacity-title">Chuồng {label}</span>
        {isFull ? (
          <span className="capacity-flag full">Đầy chuồng ({used}/{total})</span>
        ) : (
          <span className="capacity-flag ok">Còn {available} trống</span>
        )}
      </div>
      <div className="capacity-metric">
        <strong>
          {used} / {total}
        </strong>
        <span className="capacity-sub"> (còn {available})</span>
      </div>
      <div className="progress-track" aria-hidden="true">
        <div
          className={`progress-fill ${isFull ? "full" : ""}`}
          style={{ width: `${percent}%` }}
        />
      </div>
    </div>
  );
}

export default function DailyReportCard({
  reportDate,
  onReportDateChange,
  report,
  loading,
  error,
  onFetchReport,
}) {
  function handleSubmit(event) {
    event.preventDefault();
    onFetchReport(reportDate);
  }

  return (
    <section className="card" aria-labelledby="daily-report-heading">
      <div className="card-header-row">
        <div>
          <h3 id="daily-report-heading">Báo cáo công suất và doanh thu theo ngày</h3>
          <p className="card-subtitle">
            Công suất tính theo đơn <strong>BOOKED</strong> và doanh thu tính theo đơn{" "}
            <strong>COMPLETED</strong> có ngày nhận tương ứng.
          </p>
        </div>
      </div>

      <form className="filter-row" onSubmit={handleSubmit}>
        <input
          type="date"
          aria-label="Chọn ngày xem báo cáo"
          value={reportDate}
          onChange={(event) => onReportDateChange(event.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? "Đang tải..." : "Xem báo cáo"}
        </button>
      </form>

      {error && (
        <div className="inline-alert err" role="alert">
          <div className="alert-row">
            <span>{error}</span>
            <button
              type="button"
              className="secondary btn-sm"
              onClick={() => onFetchReport(reportDate)}
            >
              Thử lại
            </button>
          </div>
        </div>
      )}

      {loading && !report && (
        <div className="state-box">Đang tải báo cáo ngày {reportDate}...</div>
      )}

      {report && (
        <div className={`report-content ${loading ? "is-loading" : ""}`}>
          <div className="report-date-tag">
            Dữ liệu ngày: <strong>{report.date}</strong>
          </div>

          <h4 className="section-mini-title">Công suất chuồng (BOOKED)</h4>
          <div className="capacity-grid">
            <CapacityItem label="SMALL" stats={report.capacity?.small} />
            <CapacityItem label="LARGE" stats={report.capacity?.large} />
          </div>

          <h4 className="section-mini-title">Thống kê đơn hoàn tất (COMPLETED)</h4>
          <div className="kpi-grid">
            <div className="kpi-card">
              <span className="kpi-label">Số đơn hoàn tất</span>
              <strong className="kpi-value">{report.completedCount ?? 0}</strong>
            </div>
            <div className="kpi-card">
              <span className="kpi-label">Doanh thu gốc</span>
              <strong className="kpi-value">{formatVnd(report.totalBasePrice)}</strong>
            </div>
            <div className="kpi-card">
              <span className="kpi-label">Tổng phí đổi lịch</span>
              <strong className="kpi-value">{formatVnd(report.totalRescheduleFee)}</strong>
            </div>
            <div className="kpi-card">
              <span className="kpi-label">Tổng giảm giá</span>
              <strong className="kpi-value kpi-discount">
                {formatVnd(report.totalDiscount)}
              </strong>
            </div>
            <div className="kpi-card kpi-card-highlight">
              <span className="kpi-label">Doanh thu thực thu</span>
              <strong className="kpi-value">{formatVnd(report.totalFinalAmount)}</strong>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
