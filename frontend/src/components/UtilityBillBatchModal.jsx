import { UploadOutlined } from '@ant-design/icons';
import { Alert, App, Button, DatePicker, Input, Modal, Select, Space, Table, Typography, Upload } from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { MONTH_FORMAT } from '../utils/date';
import { UTILITY_TYPE, toOptions } from '../utils/enums';
import { formatCurrency } from '../utils/format';
import MoneyInput from './MoneyInput';

/**
 * Đọc CSV 2 cột "mã căn, số tiền" (dòng tiêu đề tuỳ chọn, ngăn cách bằng dấu phẩy hoặc chấm phẩy).
 * Số tiền chỉ giữ chữ số, VD "1.250.000" -> 1250000. Trả { amounts: Map mã căn -> số tiền, invalid: [dòng lỗi] }.
 */
function parseCsv(text) {
    const amounts = new Map();
    const invalid = [];
    text.split(/\r?\n/).forEach((line, index) => {
        const [rawCode, rawAmount] = line.split(/[,;\t]/).map((cell) => cell?.replace(/"/g, '').trim());
        if (!rawCode) return;
        const amount = Number(rawAmount?.replace(/\D/g, ''));
        if (amount > 0) amounts.set(rawCode.toUpperCase(), amount);
        else if (index > 0) invalid.push(index + 1);
    });
    return { amounts, invalid };
}

/**
 * Nhập hoá đơn hàng loạt cho một loại dịch vụ trong một tháng: POST /utility-bills/batch.
 * Backend chỉ ghi khi cả lô hợp lệ; trùng căn–loại–kỳ (trong lô hoặc đã có) trả 409 và không ghi gì.
 * - apartments: danh sách căn (căn trống bị ẩn nếu có thông tin trạng thái).
 * - onSubmit(list): gọi createUtilityBillsBatch, trả Promise.
 */
export default function UtilityBillBatchModal({ open, apartments = [], onCancel, onSubmit }) {
    const { message } = App.useApp();
    const [utilityType, setUtilityType] = useState('DIEN');
    const [period, setPeriod] = useState(dayjs().startOf('month'));
    const [amounts, setAmounts] = useState({});
    const [search, setSearch] = useState('');
    const [submitting, setSubmitting] = useState(false);

    useEffect(() => {
        if (open) {
            setAmounts({});
            setSearch('');
        }
    }, [open]);

    const rows = useMemo(() => {
        const q = search.trim().toLowerCase();
        return apartments.filter((a) => a.status !== 'VACANT' && (!q || a.apartmentCode.toLowerCase().includes(q)));
    }, [apartments, search]);

    const filled = Object.entries(amounts).filter(([, amount]) => amount > 0);
    const total = filled.reduce((sum, [, amount]) => sum + amount, 0);

    const handleCsv = (file) => {
        file.text().then((text) => {
            const { amounts: parsed, invalid } = parseCsv(text);
            const byCode = new Map(apartments.map((a) => [a.apartmentCode.toUpperCase(), a.id]));
            const next = { ...amounts };
            const unknown = [];
            parsed.forEach((amount, code) => {
                if (byCode.has(code)) next[byCode.get(code)] = amount;
                else if (code !== 'MÃ CĂN' && code !== 'MA CAN') unknown.push(code);
            });
            setAmounts(next);
            message.success(`Đã điền số tiền cho ${parsed.size - unknown.length} căn từ ${file.name}`);
            if (unknown.length) message.warning(`Không tìm thấy căn: ${unknown.join(', ')}`);
            if (invalid.length) message.warning(`Bỏ qua dòng số tiền không hợp lệ: ${invalid.join(', ')}`);
        });
        return false; // không upload lên server
    };

    const handleOk = async () => {
        if (!filled.length) {
            message.warning('Chưa nhập số tiền cho căn nào');
            return;
        }
        setSubmitting(true);
        try {
            await onSubmit(
                filled.map(([apartmentId, amount]) => ({
                    apartmentId: Number(apartmentId),
                    utilityType,
                    billingMonth: period.month() + 1,
                    billingYear: period.year(),
                    amount,
                }))
            );
        } catch (error) {
            message.error(getErrorMessage(error, 'Không lưu được lô hoá đơn'));
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <Modal
            open={open}
            title="Nhập hoá đơn hàng loạt"
            okText={`Lưu ${filled.length} hoá đơn`}
            cancelText="Huỷ"
            onOk={handleOk}
            onCancel={onCancel}
            confirmLoading={submitting}
            width={640}
            mask={{ closable: false }}
        >
            <Space wrap style={{ marginBottom: 12 }}>
                <Select value={utilityType} onChange={setUtilityType} options={toOptions(UTILITY_TYPE)} style={{ width: 130 }} />
                <DatePicker picker="month" format={MONTH_FORMAT} value={period} onChange={(v) => v && setPeriod(v)} allowClear={false} />
                <Input.Search placeholder="Lọc mã căn" allowClear onChange={(e) => setSearch(e.target.value)} style={{ width: 160 }} />
                <Upload accept=".csv,.txt" showUploadList={false} beforeUpload={handleCsv}>
                    <Button icon={<UploadOutlined />}>Nạp từ CSV</Button>
                </Upload>
            </Space>
            <Alert
                type="info"
                showIcon
                style={{ marginBottom: 12 }}
                message="Để trống số tiền ở căn không có hoá đơn. Nếu một căn đã có hoá đơn cùng loại trong tháng, cả lô sẽ không được lưu."
                description="File CSV gồm 2 cột: mã căn, số tiền. VD: P601,850000"
            />
            <Table
                rowKey="id"
                size="small"
                dataSource={rows}
                pagination={false}
                scroll={{ y: 320 }}
                columns={[
                    { title: 'Căn hộ', dataIndex: 'apartmentCode', width: 120 },
                    { title: 'Chủ căn', dataIndex: 'ownerName', render: (v) => v ?? '' },
                    {
                        title: 'Số tiền',
                        key: 'amount',
                        width: 200,
                        render: (_, a) => (
                            <MoneyInput
                                size="small"
                                min={1}
                                value={amounts[a.id]}
                                onChange={(value) => setAmounts((prev) => ({ ...prev, [a.id]: value ?? undefined }))}
                            />
                        ),
                    },
                ]}
            />
            <Typography.Paragraph style={{ marginTop: 12, marginBottom: 0 }}>
                {filled.length} căn · Tổng {formatCurrency(total)}
            </Typography.Paragraph>
        </Modal>
    );
}
