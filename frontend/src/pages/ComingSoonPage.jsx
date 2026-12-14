import { Result } from 'antd';

/**
 * Trang tạm cho các chức năng chưa làm, để menu và đường dẫn đã có đủ.
 * Khi làm xong chức năng nào, thay ComingSoonPage bằng trang thật trong routes/AppRoutes.jsx.
 */
export default function ComingSoonPage({ title }) {
    return <Result status="info" title={title} subTitle="Chức năng đang được phát triển." />;
}
