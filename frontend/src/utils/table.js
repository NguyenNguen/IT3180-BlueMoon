/**
 * Tiện ích sắp xếp / tìm kiếm cho các bảng antd ở frontend.
 * Dữ liệu được tải đủ về trình duyệt rồi lọc, sắp xếp tại chỗ.
 */

/** Bỏ dấu tiếng Việt, đổi đ -> d, chữ thường: "Nguyễn Đức" -> "nguyen duc". */
export function normalizeText(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .normalize('NFD')
        .replace(/[̀-ͯ]/g, '')
        .replace(/đ/g, 'd')
        .replace(/Đ/g, 'D')
        .toLowerCase()
        .trim();
}

/**
 * true nếu chuỗi tìm kiếm nằm trong ít nhất một giá trị (khớp một phần, không phân biệt hoa thường / dấu).
 * Gõ nhiều từ thì mọi từ đều phải xuất hiện, không cần đúng thứ tự: "nam p10" khớp căn P1002 của Trần Văn Nam.
 */
export function matchesSearch(query, ...values) {
    const words = normalizeText(query).split(/\s+/).filter(Boolean);
    if (!words.length) return true;
    const haystack = values.map(normalizeText).join(' ');
    return words.every((word) => haystack.includes(word));
}

const collator = new Intl.Collator('vi', { numeric: true, sensitivity: 'base' });
const isBlank = (v) => v === null || v === undefined || v === '';

/** Giá trị rỗng luôn xếp cuối khi tăng dần. */
const compareBlank = (a, b) => (isBlank(a) ? (isBlank(b) ? 0 : 1) : isBlank(b) ? -1 : null);

const toGetter = (key) => (typeof key === 'function' ? key : (record) => record[key]);

/** So sánh chữ theo tiếng Việt, số trong chuỗi so như số: P601 < P1002. */
export function byText(key) {
    const get = toGetter(key);
    return (a, b) => {
        const va = get(a);
        const vb = get(b);
        return compareBlank(va, vb) ?? collator.compare(String(va), String(vb));
    };
}

/** So sánh số (chấp nhận chuỗi số như "1500000.00"). */
export function byNumber(key) {
    const get = toGetter(key);
    return (a, b) => {
        const va = get(a);
        const vb = get(b);
        return compareBlank(va, vb) ?? Number(va) - Number(vb);
    };
}

/** So sánh ngày / giờ dạng chuỗi ISO. */
export function byDate(key) {
    const get = toGetter(key);
    return (a, b) => {
        const va = get(a);
        const vb = get(b);
        return compareBlank(va, vb) ?? new Date(va).getTime() - new Date(vb).getTime();
    };
}

/** So sánh boolean: true trước false khi tăng dần. */
export function byBoolean(key) {
    const get = toGetter(key);
    return (a, b) => Number(Boolean(get(b))) - Number(Boolean(get(a)));
}

/** So sánh enum theo nhãn hiển thị (VD map = APARTMENT_STATUS có { label }). */
export function byEnumLabel(key, map) {
    return byText((record) => {
        const value = toGetter(key)(record);
        return map?.[value]?.label ?? value;
    });
}
