/**
 * Bỏ các ô để trống (chuỗi rỗng / chỉ có khoảng trắng / null) khỏi body gửi lên API.
 * Backend kiểm tra các trường không bắt buộc bằng @Pattern "không được toàn khoảng trắng",
 * nên gửi "" sẽ bị báo lỗi 400; với API PATCH, trường bị bỏ đi nghĩa là giữ nguyên giá trị cũ.
 */
export function omitBlank(values) {
    return Object.fromEntries(
        Object.entries(values).filter(
            ([, value]) => value !== null && value !== undefined && !(typeof value === 'string' && value.trim() === '')
        )
    );
}

/** Rule của Form: mật khẩu không vượt quá 72 byte UTF-8 (giới hạn của BCrypt bên backend). */
export const passwordMaxBytesRule = {
    validator: (_, value) =>
        !value || new TextEncoder().encode(value).length <= 72
            ? Promise.resolve()
            : Promise.reject(new Error('Mật khẩu quá dài (tối đa 72 byte)')),
};
