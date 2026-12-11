import { DatePicker, Form, Input, Select } from 'antd';
import dayjs from 'dayjs';
import { DATE_FORMAT, isFutureDate, toDateString, toDayjs } from '../utils/date';
import { VEHICLE_STATUS, VEHICLE_TYPE, toOptions } from '../utils/enums';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';

const toFormValues = (vehicle) => ({
    ...vehicle,
    registeredDate: toDayjs(vehicle.registeredDate),
});

/**
 * Popup đăng ký / sửa xe gửi, theo VehicleRequest của backend (POST / PUT /vehicles).
 * - vehicle: null khi đăng ký mới, VehicleResponse khi sửa.
 * - apartments: danh sách căn hộ cho ô chọn căn hộ.
 * - defaultApartmentId: chọn sẵn căn hộ (không bắt buộc).
 * Khi sửa mà không đổi trạng thái thì không gửi status (backend giữ nguyên). ACCOUNTANT không được
 * chuyển xe đang gửi sang ngừng gửi (403), việc đó dành cho ADMIN / MANAGER.
 */
export default function VehicleFormModal({ open, vehicle, apartments, defaultApartmentId, onCancel, onSubmit }) {
    const toRequest = ({ status, ...values }) => ({
        ...values,
        ownerName: values.ownerName?.trim() || null,
        registeredDate: toDateString(values.registeredDate),
        ...(vehicle && status === vehicle.status ? {} : { status }),
    });

    return (
        <FormModal
            open={open}
            record={vehicle}
            title={vehicle ? `Sửa xe ${vehicle.licensePlate}` : 'Đăng ký gửi xe'}
            okText={vehicle ? 'Lưu' : 'Đăng ký'}
            initialValues={{
                apartmentId: defaultApartmentId,
                vehicleType: 'XE_MAY',
                status: 'ACTIVE',
                registeredDate: dayjs(),
            }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                <ApartmentSelect apartments={apartments} />
            </Form.Item>
            <Form.Item
                name="licensePlate"
                label="Biển số"
                normalize={(value) => value?.toUpperCase()}
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập biển số' },
                    { max: 20, message: 'Tối đa 20 ký tự' },
                    { pattern: /^[0-9A-Z.\- ]+$/, message: 'Biển số chỉ gồm chữ, số, dấu chấm và gạch ngang' },
                ]}
            >
                <Input placeholder="VD: 29A-123.45, 29B1-678.90" />
            </Form.Item>
            <Form.Item name="vehicleType" label="Loại xe" rules={[{ required: true }]}>
                <Select options={toOptions(VEHICLE_TYPE)} />
            </Form.Item>
            <Form.Item name="ownerName" label="Chủ xe" rules={[{ max: 100, message: 'Tối đa 100 ký tự' }]}>
                <Input />
            </Form.Item>
            <Form.Item name="registeredDate" label="Ngày đăng ký">
                <DatePicker format={DATE_FORMAT} disabledDate={isFutureDate} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="status" label="Trạng thái" rules={[{ required: true }]}>
                <Select options={toOptions(VEHICLE_STATUS)} />
            </Form.Item>
        </FormModal>
    );
}
