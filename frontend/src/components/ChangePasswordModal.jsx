import { Form, Input } from 'antd';
import { passwordMaxBytesRule } from '../utils/form';
import FormModal from './FormModal';

/** Ô "Nhập lại mật khẩu mới" chỉ để kiểm tra ở frontend, không gửi lên backend. */
const toRequest = ({ currentPassword, newPassword }) => ({ currentPassword, newPassword });

/**
 * Popup đổi mật khẩu: POST /auth/me/change-password (ChangePasswordRequest).
 * Mật khẩu hiện tại sai thì backend trả lỗi, FormModal tự hiện thông báo.
 */
export default function ChangePasswordModal({ open, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={null}
            title="Đổi mật khẩu"
            okText="Đổi mật khẩu"
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item
                name="currentPassword"
                label="Mật khẩu hiện tại"
                rules={[{ required: true, message: 'Vui lòng nhập mật khẩu hiện tại' }]}
            >
                <Input.Password autoComplete="current-password" />
            </Form.Item>
            <Form.Item
                name="newPassword"
                label="Mật khẩu mới"
                rules={[{ required: true, message: 'Vui lòng nhập mật khẩu mới' }, passwordMaxBytesRule]}
            >
                <Input.Password autoComplete="new-password" />
            </Form.Item>
            <Form.Item
                name="confirmPassword"
                label="Nhập lại mật khẩu mới"
                dependencies={['newPassword']}
                rules={[
                    { required: true, message: 'Vui lòng nhập lại mật khẩu mới' },
                    ({ getFieldValue }) => ({
                        validator: (_, value) =>
                            !value || value === getFieldValue('newPassword')
                                ? Promise.resolve()
                                : Promise.reject(new Error('Mật khẩu nhập lại không khớp')),
                    }),
                ]}
            >
                <Input.Password autoComplete="new-password" />
            </Form.Item>
        </FormModal>
    );
}
