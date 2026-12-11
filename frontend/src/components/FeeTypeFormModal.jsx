import { Form, Input, Select, Switch } from 'antd';
import { FEE_CATEGORY, toOptions } from '../utils/enums';
import FormModal from './FormModal';
import MoneyInput from './MoneyInput';

/** Ô nhóm phí và đơn giá: chọn Tự nguyện thì đơn giá về 0 và bị khoá. */
function CategoryAndPriceFields() {
    const form = Form.useFormInstance();
    const isVoluntary = Form.useWatch('category', form) === 'TU_NGUYEN';

    const handleCategoryChange = (category) => {
        if (category === 'TU_NGUYEN') form.setFieldValue('unitPrice', 0);
    };

    return (
        <>
            <Form.Item name="category" label="Nhóm phí" rules={[{ required: true }]}>
                <Select options={toOptions(FEE_CATEGORY)} onChange={handleCategoryChange} />
            </Form.Item>
            <Form.Item
                name="unitPrice"
                label="Đơn giá"
                extra={isVoluntary ? 'Khoản tự nguyện không có đơn giá, mỗi hộ đóng tuỳ tâm.' : undefined}
                rules={[{ required: true, message: 'Vui lòng nhập đơn giá' }]}
            >
                <MoneyInput disabled={isVoluntary} />
            </Form.Item>
        </>
    );
}

/**
 * Popup thêm / sửa khoản thu (loại phí). Ràng buộc theo FeeTypeRequest của backend.
 * - feeType: null khi thêm mới, object khi sửa.
 * Khoản tự nguyện (TU_NGUYEN) luôn có đơn giá 0, mỗi hộ đóng tuỳ tâm.
 */
export default function FeeTypeFormModal({ open, feeType, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={feeType}
            title={feeType ? `Sửa khoản thu ${feeType.name}` : 'Thêm khoản thu'}
            initialValues={{ category: 'BAT_BUOC', unitPrice: 0, isActive: true }}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item
                name="name"
                label="Tên khoản thu"
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập tên khoản thu' },
                    { max: 150, message: 'Tối đa 150 ký tự' },
                ]}
            >
                <Input placeholder="VD: Phí dịch vụ chung cư" />
            </Form.Item>
            <CategoryAndPriceFields />
            <Form.Item name="unit" label="Đơn vị tính" rules={[{ max: 50, message: 'Tối đa 50 ký tự' }]}>
                <Input placeholder="VD: VND/m2/tháng, VND/xe/tháng" />
            </Form.Item>
            <Form.Item name="description" label="Mô tả">
                <Input.TextArea rows={3} />
            </Form.Item>
            <Form.Item name="isActive" label="Đang áp dụng" valuePropName="checked">
                <Switch />
            </Form.Item>
        </FormModal>
    );
}
