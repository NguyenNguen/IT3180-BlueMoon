import { Descriptions, Form, Input } from 'antd';
import { PAYMENT_STATUS } from '../utils/enums';
import { formatCurrency } from '../utils/format';
import ApartmentSelect from './ApartmentSelect';
import EnumTag from './EnumTag';
import FormModal from './FormModal';
import MoneyInput from './MoneyInput';

/**
 * Popup ghi nhận một lần nộp tiền (POST /payments/pay). Theo PaymentService của backend:
 * - Số tiền nhập là số nộp LẦN NÀY, backend cộng dồn vào amountPaid và tự cập nhật trạng thái.
 * - Khoản bắt buộc: căn hộ phải có công nợ sẵn (đã "sinh công nợ" cho đợt thu),
 *   và không được nộp vượt số còn thiếu.
 * - Khoản tự nguyện: nộp bao nhiêu cũng được, căn hộ chưa có dòng nào thì backend tự tạo.
 *
 * Props:
 * - campaign: đợt thu (FeeCampaignResponse), bắt buộc.
 * - payment: dòng công nợ đang chọn (PaymentResponse). Với khoản tự nguyện có thể để null
 *   để ghi nhận đóng góp của một căn hộ bất kỳ, khi đó chọn căn hộ trong `apartments`.
 */
export default function PaymentFormModal({ open, campaign, payment, apartments = [], onCancel, onSubmit }) {
    const isVoluntary = campaign?.feeCategory === 'TU_NGUYEN';
    const remaining = payment ? Number(payment.amountDue) - Number(payment.amountPaid) : null;

    // Không điền lại note cũ: backend lưu lịch sử các lần nộp trong note, note gửi lên chỉ là ghi chú lần này
    const toFormValues = (p) => ({
        amountPaid: isVoluntary ? undefined : remaining,
        payerName: p.payerName,
    });

    const toRequest = (values) => ({
        ...values,
        apartmentId: payment?.apartmentId ?? values.apartmentId,
        campaignId: campaign?.id,
    });

    return (
        <FormModal
            open={open}
            record={payment}
            title={isVoluntary ? 'Ghi nhận đóng góp' : 'Thu phí'}
            okText="Xác nhận thu"
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Descriptions column={1} size="small" bordered style={{ marginBottom: 16 }}>
                <Descriptions.Item label="Đợt thu">{campaign?.title}</Descriptions.Item>
                {payment && <Descriptions.Item label="Căn hộ">{payment.apartmentCode}</Descriptions.Item>}
                {payment && !isVoluntary && (
                    <>
                        <Descriptions.Item label="Phải nộp">{formatCurrency(payment.amountDue)}</Descriptions.Item>
                        <Descriptions.Item label="Đã nộp">{formatCurrency(payment.amountPaid)}</Descriptions.Item>
                        <Descriptions.Item label="Còn thiếu">
                            <strong>{formatCurrency(remaining)}</strong>
                        </Descriptions.Item>
                    </>
                )}
                {payment && isVoluntary && (
                    <Descriptions.Item label="Đã đóng góp">{formatCurrency(payment.amountPaid)}</Descriptions.Item>
                )}
                {payment && (
                    <Descriptions.Item label="Trạng thái">
                        <EnumTag map={PAYMENT_STATUS} value={payment.status} />
                    </Descriptions.Item>
                )}
            </Descriptions>

            {!payment && (
                <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                    <ApartmentSelect apartments={apartments} />
                </Form.Item>
            )}
            <Form.Item
                name="amountPaid"
                label="Số tiền nộp lần này"
                rules={[
                    { required: true, message: 'Vui lòng nhập số tiền' },
                    { type: 'number', min: 1, message: 'Số tiền nộp phải lớn hơn 0' },
                    ...(remaining !== null && !isVoluntary
                        ? [{ type: 'number', max: remaining, message: `Không được vượt số còn thiếu (${formatCurrency(remaining)})` }]
                        : []),
                ]}
            >
                <MoneyInput autoFocus />
            </Form.Item>
            <Form.Item
                name="payerName"
                label="Người nộp"
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập tên người nộp' },
                    { max: 100, message: 'Tối đa 100 ký tự' },
                ]}
            >
                <Input />
            </Form.Item>
            <Form.Item name="note" label="Ghi chú">
                <Input.TextArea rows={2} placeholder="VD: Nộp tiền mặt, chuyển khoản..." />
            </Form.Item>
        </FormModal>
    );
}
