import { Form, Input } from 'antd';
import { omitBlank } from '../utils/form';
import FormModal from './FormModal';

/**
 * Popup sửa thông tin cá nhân: PATCH /auth/me (UpdateProfileRequest).
 * Ô để trống được bỏ khỏi body, backend giữ nguyên giá trị cũ.
 * - profile: thông tin hiện tại (ProfileResponse: id, username, fullName, email, phone).
 */
export default function ProfileFormModal({ open, profile, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={profile}
            title="Thông tin cá nhân"
            toRequest={omitBlank}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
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
        </FormModal>
    );
}
