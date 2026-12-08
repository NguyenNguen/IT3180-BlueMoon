import { Form, Input, Select, Switch } from 'antd';
import { ROLE, toOptions } from '../utils/enums';
import FormModal from './FormModal';

/** Ô "Nhập lại mật khẩu" chỉ để kiểm tra ở frontend, không gửi lên backend. */
function toRequest(values) {
    const data = { ...values };
    delete data.confirmPassword;
    return data;
}

/**
 * Popup tạo / sửa tài khoản Ban quản trị (chỉ ADMIN). Ràng buộc theo bảng users trong schema.sql.
 * - user: null khi tạo mới, object khi sửa.
 * Khi sửa: không đổi được tên đăng nhập, và không đổi mật khẩu ở đây (mật khẩu chỉ nhập lúc tạo).
 */
export default function UserFormModal({ open, user, onCancel, onSubmit }) {
    const isEdit = Boolean(user);

    return (
        <FormModal
            open={open}
            record={user}
            title={isEdit ? `Sửa tài khoản ${user.username}` : 'Tạo tài khoản'}
            okText={isEdit ? 'Lưu' : 'Tạo'}
            initialValues={{ role: 'MANAGER', isActive: true }}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item
                name="username"
                label="Tên đăng nhập"
                rules={[
                    { required: true, message: 'Vui lòng nhập tên đăng nhập' },
                    { min: 3, max: 50, message: 'Từ 3 đến 50 ký tự' },
                    { pattern: /^[a-zA-Z0-9_.]+$/, message: 'Chỉ gồm chữ không dấu, số, dấu chấm và gạch dưới' },
                ]}
            >
                <Input disabled={isEdit} autoComplete="off" />
            </Form.Item>
            {!isEdit && (
                <>
                    <Form.Item
                        name="password"
                        label="Mật khẩu"
                        rules={[
                            { required: true, message: 'Vui lòng nhập mật khẩu' },
                            { min: 6, message: 'Mật khẩu tối thiểu 6 ký tự' },
                        ]}
                    >
                        <Input.Password autoComplete="new-password" />
                    </Form.Item>
                    <Form.Item
                        name="confirmPassword"
                        label="Nhập lại mật khẩu"
                        dependencies={['password']}
                        rules={[
                            { required: true, message: 'Vui lòng nhập lại mật khẩu' },
                            ({ getFieldValue }) => ({
                                validator: (_, value) =>
                                    !value || value === getFieldValue('password')
                                        ? Promise.resolve()
                                        : Promise.reject(new Error('Mật khẩu nhập lại không khớp')),
                            }),
                        ]}
                    >
                        <Input.Password autoComplete="new-password" />
                    </Form.Item>
                </>
            )}
            <Form.Item
                name="fullName"
                label="Họ và tên"
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập họ tên' },
                    { max: 100, message: 'Tối đa 100 ký tự' },
                ]}
            >
                <Input />
            </Form.Item>
            <Form.Item
                name="email"
                label="Email"
                rules={[
                    { type: 'email', message: 'Email không hợp lệ' },
                    { max: 100, message: 'Tối đa 100 ký tự' },
                ]}
            >
                <Input />
            </Form.Item>
            <Form.Item
                name="phone"
                label="Số điện thoại"
                rules={[{ pattern: /^0\d{9,10}$/, message: 'Số điện thoại không hợp lệ' }]}
            >
                <Input />
            </Form.Item>
            <Form.Item name="role" label="Vai trò" rules={[{ required: true }]}>
                <Select options={toOptions(ROLE)} />
            </Form.Item>
            <Form.Item name="isActive" label="Đang hoạt động" valuePropName="checked">
                <Switch />
            </Form.Item>
        </FormModal>
    );
}
