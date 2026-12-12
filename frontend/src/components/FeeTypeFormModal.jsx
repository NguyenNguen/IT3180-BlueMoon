import { Form, Input, Select, Switch } from 'antd';
import { FEE_CATEGORY, VEHICLE_TYPE, toOptions } from '../utils/enums';
import FormModal from './FormModal';
import MoneyInput from './MoneyInput';

/**
 * Ô nhóm phí, loại xe và đơn giá.
 * - Tự nguyện: đơn giá về 0 và bị khoá.
 * - Gửi xe: phải chọn loại xe tính phí (XE_MAY / O_TO), công nợ = đơn giá × số xe đúng loại đang gửi.
 */
function CategoryAndPriceFields({ feeType }) {
    const form = Form.useFormInstance();
    const category = Form.useWatch('category', form);
    const isVoluntary = category === 'TU_NGUYEN';
    const isParking = category === 'GUI_XE';
    const isLegacyParking = feeType?.category === 'GUI_XE' && !feeType.parkingVehicleType;

    const handleCategoryChange = (value) => {
        if (value === 'TU_NGUYEN') form.setFieldValue('unitPrice', 0);
        if (value !== 'GUI_XE') form.setFieldValue('parkingVehicleType', undefined);
    };

    return (
        <>
            <Form.Item
                name="category"
                label="Nhóm phí"
                rules={[{ required: true, message: 'Vui lòng chọn nhóm phí' }]}
                extra={feeType ? 'Loại phí đã có đợt thu thì không đổi được nhóm phí.' : undefined}
            >
                <Select options={toOptions(FEE_CATEGORY)} onChange={handleCategoryChange} />
            </Form.Item>
            {isParking && (
                <Form.Item
                    name="parkingVehicleType"
                    label="Loại xe tính phí"
                    rules={[{ required: !feeType || isLegacyParking, message: 'Vui lòng chọn loại xe' }]}
                    extra={
                        isLegacyParking
                            ? 'Loại phí cũ chưa phân loại xe: cần chọn loại xe thì mới tạo được đợt thu.'
                            : 'Công nợ = đơn giá × số xe đang gửi đúng loại này của căn hộ.'
                    }
                >
                    <Select options={toOptions(VEHICLE_TYPE)} placeholder="Chọn loại xe" />
                </Form.Item>
            )}
            <Form.Item
                name="unitPrice"
                label="Đơn giá"
                extra={
                    isVoluntary
                        ? 'Khoản tự nguyện không có đơn giá, mỗi hộ đóng tuỳ tâm.'
                        : feeType
                          ? 'Đơn giá mới chỉ áp dụng cho các đợt thu tạo sau.'
                          : undefined
                }
                rules={[{ required: true, message: 'Vui lòng nhập đơn giá' }]}
            >
                <MoneyInput disabled={isVoluntary} />
            </Form.Item>
        </>
    );
}

/**
 * Popup thêm / sửa khoản thu (loại phí). Ràng buộc theo FeeTypeRequest của backend.
 * - feeType: null khi thêm mới, object (FeeTypeResponse) khi sửa.
 * Khoản tự nguyện (TU_NGUYEN) luôn có đơn giá 0, mỗi hộ đóng tuỳ tâm.
 */
export default function FeeTypeFormModal({ open, feeType, onCancel, onSubmit }) {
    // Theo tài liệu flow 3: khi sửa, bỏ parkingVehicleType nếu không đổi để giữ phân loại hiện tại;
    // nhóm phí khác GUI_XE thì không gửi trường này.
    const toRequest = (values) => {
        const { parkingVehicleType, ...rest } = values;
        const keep = values.category === 'GUI_XE' && parkingVehicleType && parkingVehicleType !== feeType?.parkingVehicleType;
        return keep ? { ...rest, parkingVehicleType } : rest;
    };

    return (
        <FormModal
            open={open}
            record={feeType}
            title={feeType ? `Sửa khoản thu ${feeType.name}` : 'Thêm khoản thu'}
            initialValues={{ category: 'BAT_BUOC', unitPrice: 0, isActive: true }}
            toRequest={toRequest}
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
            <CategoryAndPriceFields feeType={feeType} />
            <Form.Item name="unit" label="Đơn vị tính" rules={[{ max: 50, message: 'Tối đa 50 ký tự' }]}>
                <Input placeholder="VD: VND/m2/thang, VND/xe/thang" />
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
