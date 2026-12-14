import dayjs from 'dayjs';

/*
 * Chuyển đổi ngày giữa API và DatePicker của Ant Design.
 * Backend (LocalDate / LocalDateTime) nhận và trả chuỗi "2026-12-08" / "2026-12-08T10:30:00",
 * còn DatePicker làm việc với đối tượng dayjs.
 */

/** Định dạng hiển thị trên DatePicker. */
export const DATE_FORMAT = 'DD/MM/YYYY';
export const DATE_TIME_FORMAT = 'HH:mm DD/MM/YYYY';
export const MONTH_FORMAT = 'MM/YYYY';

/** "2026-12-08" -> dayjs, rỗng -> null */
export function toDayjs(value) {
    return value ? dayjs(value) : null;
}

/** dayjs -> "2026-12-08" (LocalDate), rỗng -> null */
export function toDateString(value) {
    return value ? dayjs(value).format('YYYY-MM-DD') : null;
}

/** dayjs -> "2026-12-08T10:30:00" (LocalDateTime), rỗng -> null */
export function toDateTimeString(value) {
    return value ? dayjs(value).format('YYYY-MM-DDTHH:mm:ss') : null;
}

/** Dùng cho disabledDate của DatePicker: chặn chọn ngày trong tương lai. */
export function isFutureDate(current) {
    return current && current.isAfter(dayjs(), 'day');
}

/**
 * Rule của Form: ngày ở ô này không được trước ngày ở ô `startField`.
 * Ví dụ: rules={[notBefore('moveInDate', 'Ngày chuyển đi phải sau ngày chuyển đến')]}
 */
export function notBefore(startField, message) {
    return ({ getFieldValue }) => ({
        validator(_, value) {
            const start = getFieldValue(startField);
            if (!value || !start || !value.isBefore(start, 'day')) return Promise.resolve();
            return Promise.reject(new Error(message));
        },
    });
}
