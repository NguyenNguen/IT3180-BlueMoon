import { DatePicker, Form, Input, InputNumber, Select, Typography } from 'antd';
import dayjs from 'dayjs';
import { DATE_FORMAT, notBefore, toDateString, toDayjs } from '../utils/date';
import { formatCurrency } from '../utils/format';
import FormModal from './FormModal';

const toFormValues = (campaign) => ({
    ...campaign,
    startDate: toDayjs(campaign.startDate),
    dueDate: toDayjs(campaign.dueDate),
});

const toRequest = (values) => ({
    ...values,
    startDate: toDateString(values.startDate),
    dueDate: toDateString(values.dueDate),
});

/**
 * Đơn giá áp dụng cho đợt thu. Khi tạo, backend chụp lại đơn giá hiện tại của khoản thu,
 * nên về sau sửa đơn giá khoản thu cũng không ảnh hưởng tới đợt thu đã tạo.
 */
function UnitPriceHint({ feeTypes, campaign }) {
    const feeTypeId = Form.useWatch('feeTypeId');
    const feeType = feeTypes.find((f) => f.id === feeTypeId);
    if (!feeType) return null;

    const unitPrice = campaign ? campaign.unitPrice : feeType.unitPrice;
    const text =
        feeType.category === 'TU_NGUYEN'
            ? 'Khoản tự nguyện: các hộ đóng tuỳ tâm, không sinh công nợ.'
            : `Đơn giá áp dụng: ${formatCurrency(unitPrice)}${feeType.unit ? ` (${feeType.unit})` : ''}`;
    return (
        <Typography.Paragraph type="secondary" style={{ marginTop: -16 }}>
            {text}
        </Typography.Paragraph>
    );
}

/**
 * Popup tạo / sửa đợt thu. Ràng buộc theo FeeCampaignRequest của backend.
 * - campaign: null khi tạo mới, object (FeeCampaignResponse) khi sửa.
 * - feeTypes: danh sách khoản thu (getFeeTypes). Khi tạo chỉ chọn được khoản đang áp dụng.
 * Backend không cho đổi khoản thu của đợt đã tạo, nên ô này bị khoá khi sửa.
 */
export default function FeeCampaignFormModal({ open, campaign, feeTypes = [], onCancel, onSubmit }) {
    const now = dayjs();
    const feeTypeOptions = feeTypes
        .filter((f) => f.isActive || f.id === campaign?.feeTypeId)
        .map((f) => ({ value: f.id, label: f.name }));

    return (
        <FormModal
            open={open}
            record={campaign}
            title={campaign ? `Sửa đợt thu ${campaign.title}` : 'Tạo đợt thu'}
            okText={campaign ? 'Lưu' : 'Tạo'}
            initialValues={{ billingMonth: now.month() + 1, billingYear: now.year() }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="feeTypeId" label="Khoản thu" rules={[{ required: true, message: 'Vui lòng chọn khoản thu' }]}>
                <Select
                    options={feeTypeOptions}
                    showSearch={{ optionFilterProp: 'label' }}
                    placeholder="Chọn khoản thu"
                    disabled={Boolean(campaign)}
                />
            </Form.Item>
            <UnitPriceHint feeTypes={feeTypes} campaign={campaign} />
            <Form.Item
                name="title"
                label="Tên đợt thu"
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập tên đợt thu' },
                    { max: 200, message: 'Tối đa 200 ký tự' },
                ]}
            >
                <Input placeholder="VD: Phí quản lý tháng 12/2026" />
            </Form.Item>
            <Form.Item
                name="billingMonth"
                label="Tháng thu"
                extra="Bỏ trống nếu là đợt đóng góp theo năm / theo đợt."
            >
                <InputNumber min={1} max={12} precision={0} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="billingYear" label="Năm thu" rules={[{ required: true, message: 'Vui lòng nhập năm' }]}>
                <InputNumber min={2020} max={2100} precision={0} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="startDate" label="Ngày bắt đầu" rules={[{ required: true, message: 'Vui lòng chọn ngày bắt đầu' }]}>
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
                name="dueDate"
                label="Hạn nộp"
                dependencies={['startDate']}
                rules={[notBefore('startDate', 'Hạn nộp không được nhỏ hơn ngày bắt đầu')]}
            >
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
        </FormModal>
    );
}
