import { Button, Result } from 'antd';
import { useNavigate } from 'react-router-dom';

const SUB_TITLE = {
    403: 'Bạn không có quyền truy cập trang này.',
    404: 'Trang bạn tìm không tồn tại.',
};

/** Trang lỗi 403 (không đủ quyền) và 404 (sai đường dẫn). */
export default function ErrorPage({ status = 404 }) {
    const navigate = useNavigate();
    return (
        <Result
            status={String(status)}
            title={status}
            subTitle={SUB_TITLE[status]}
            extra={
                <Button type="primary" onClick={() => navigate('/dashboard')}>
                    Về trang tổng quan
                </Button>
            }
        />
    );
}
