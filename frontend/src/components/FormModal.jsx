import { App, Form, Modal } from 'antd';
import { useEffect, useState } from 'react';
import { getErrorMessage, getFieldErrors } from '../api/axiosClient';

const keepAsIs = (value) => value;

/**
 * Khung popup có form, dùng chung cho mọi form thêm / sửa (ApartmentFormModal, ResidentFormModal...).
 * Các form con chỉ cần khai báo các <Form.Item> bên trong.
 *
 * - record: null khi thêm mới, object khi sửa (truyền nguyên dòng đang chọn trong bảng).
 * - initialValues: giá trị mặc định của form khi thêm mới.
 * - toFormValues(record): đổi dữ liệu API sang giá trị form (VD: chuỗi ngày -> dayjs).
 * - toRequest(values): đổi giá trị form sang body gửi lên API (VD: dayjs -> chuỗi ngày).
 * - onSubmit(data): gọi API, trả về Promise. Thành công thì trang cha tự đóng popup và báo thành công.
 *   Nếu lỗi, popup tự hiện thông báo của backend và gắn fieldErrors vào đúng ô, trang cha không cần bắt lỗi.
 */
export default function FormModal({
    open,
    title,
    okText,
    record,
    initialValues,
    toFormValues = keepAsIs,
    toRequest = keepAsIs,
    onCancel,
    onSubmit,
    width,
    children,
}) {
    const [form] = Form.useForm();
    const { message } = App.useApp();
    const [submitting, setSubmitting] = useState(false);

    // Mỗi lần mở popup: xoá dữ liệu cũ, nếu là sửa thì điền sẵn thông tin bản ghi.
    // toFormValues không nằm trong deps vì trang cha thường truyền hàm mới mỗi lần render.
    useEffect(() => {
        if (!open) return;
        form.resetFields();
        if (record) form.setFieldsValue(toFormValues(record));
    }, [open, record, form]); // eslint-disable-line react-hooks/exhaustive-deps

    const handleOk = async () => {
        // Form nhập chưa hợp lệ: Ant Design đã tô đỏ từng ô, không làm gì thêm
        const values = await form.validateFields().catch(() => null);
        if (!values) return;
        setSubmitting(true);
        try {
            await onSubmit(toRequest(values));
        } catch (error) {
            const fieldErrors = getFieldErrors(error);
            if (fieldErrors.length) form.setFields(fieldErrors);
            message.error(getErrorMessage(error));
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <Modal
            open={open}
            title={title}
            okText={okText ?? (record ? 'Lưu' : 'Thêm')}
            cancelText="Huỷ"
            onOk={handleOk}
            onCancel={onCancel}
            confirmLoading={submitting}
            mask={{ closable: false }}
            width={width}
            forceRender
        >
            <Form form={form} layout="vertical" initialValues={initialValues} disabled={submitting}>
                {children}
            </Form>
        </Modal>
    );
}
