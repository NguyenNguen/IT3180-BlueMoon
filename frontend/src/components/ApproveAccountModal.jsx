import { Descriptions, Form, Radio } from 'antd';
import { ROLE, toOptions } from '../utils/enums';
import FormModal from './FormModal';

/**
 * Popup duyệt tài khoản tự đăng ký: POST /admin/users/{id}/approval với body { role }
 * (ApproveRegistrationRequest). Tài khoản đăng ký chưa có vai trò, admin chọn vai trò lúc duyệt.
 * Khoá tài khoản (POST /admin/users/{id}/lock) không cần nhập gì, trang cha dùng Popconfirm.
 *
 * Props:
 * - account: tài khoản đang chờ duyệt (PendingAccountResponse: id, username, fullName).
 */
export default function ApproveAccountModal({ open, account, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={account}
            title="Duyệt tài khoản"
            okText="Duyệt"
            initialValues={{ role: 'MANAGER' }}
            toFormValues={() => ({})}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Descriptions column={1} size="small" bordered style={{ marginBottom: 16 }}>
                <Descriptions.Item label="Tên đăng nhập">{account?.username}</Descriptions.Item>
                <Descriptions.Item label="Họ và tên">{account?.fullName}</Descriptions.Item>
            </Descriptions>
            <Form.Item name="role" label="Vai trò" rules={[{ required: true, message: 'Vui lòng chọn vai trò' }]}>
                <Radio.Group options={toOptions(ROLE)} optionType="button" buttonStyle="solid" />
            </Form.Item>
        </FormModal>
    );
}
