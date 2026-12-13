import { Select } from 'antd';
import { matchesSearch } from '../utils/table';

/**
 * Ô chọn căn hộ, gõ để tìm theo mã căn hộ hoặc tên chủ hộ.
 * - apartments: danh sách lấy từ getApartments() ở trang cha.
 * Các prop khác (value, onChange, disabled...) truyền thẳng cho <Select>, nên dùng được trong <Form.Item>.
 */
export default function ApartmentSelect({ apartments = [], ...props }) {
    const options = apartments.map((a) => ({
        value: a.id,
        label: a.ownerName ? `${a.apartmentCode} - ${a.ownerName}` : a.apartmentCode,
    }));

    return (
        <Select
            showSearch={{ filterOption: (input, option) => matchesSearch(input, option.label) }}
            placeholder="Chọn căn hộ"
            options={options}
            {...props}
        />
    );
}
