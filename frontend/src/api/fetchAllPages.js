/** Kích thước trang lớn nhất backend cho phép (size 1–100). */
export const MAX_PAGE_SIZE = 100;

/**
 * Gộp mọi trang của một API phân trang { items, totalElements } thành một mảng,
 * để bảng ở frontend sắp xếp / tìm kiếm trên toàn bộ dữ liệu thay vì chỉ trang đang xem.
 * - fetchPage({ page, size }): Promise<{ items, totalElements }>
 */
export async function fetchAllPages(fetchPage) {
    const all = [];
    for (let page = 0; ; page += 1) {
        const result = await fetchPage({ page, size: MAX_PAGE_SIZE });
        all.push(...result.items);
        if (all.length >= result.totalElements || result.items.length === 0) return all;
    }
}
