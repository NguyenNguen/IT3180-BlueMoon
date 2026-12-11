import { Flex, Typography } from 'antd';

/** Tiêu đề trang, bên phải là các nút thao tác (Thêm mới...). */
export default function PageHeader({ title, extra }) {
    return (
        <Flex justify="space-between" align="center" style={{ marginBottom: 16 }}>
            <Typography.Title level={3} style={{ margin: 0 }}>
                {title}
            </Typography.Title>
            {extra}
        </Flex>
    );
}
