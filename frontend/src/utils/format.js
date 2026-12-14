const vndFormatter = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const numberFormatter = new Intl.NumberFormat('vi-VN');

/** 1500000 -> "1.500.000 ₫" */
export function formatCurrency(value) {
    if (value === null || value === undefined || value === '') return '';
    return vndFormatter.format(Number(value));
}

/** 75.5 -> "75,5" */
export function formatNumber(value) {
    if (value === null || value === undefined || value === '') return '';
    return numberFormatter.format(Number(value));
}

/** "2026-12-08" hoặc "2026-12-08T10:30:00" -> "08/12/2026" */
export function formatDate(value) {
    if (!value) return '';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
}

/** "2026-12-08T10:30:00" -> "10:30 08/12/2026" */
export function formatDateTime(value) {
    if (!value) return '';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return `${date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' })} ${formatDate(value)}`;
}
