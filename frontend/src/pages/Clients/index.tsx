import React, { useEffect, useState, useRef, useCallback } from 'react';
import { Table, Tag, Button, Space, message, Modal, Descriptions, Badge } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { ReloadOutlined, StopOutlined, EyeOutlined } from '@ant-design/icons';
import { getClients, getClient, stopClient } from '@/services/api';
import type { ClientInfo } from '@/services/api';
import dayjs from 'dayjs';

const statusMap: Record<string, { color: string; text: string }> = {
  ONLINE:  { color: 'green',  text: '在线' },
  OFFLINE: { color: 'red',    text: '离线' },
  BUSY:    { color: 'orange', text: '忙碌' },
};

const Clients: React.FC = () => {
  const [clients, setClients] = useState<ClientInfo[]>([]);
  const [loading, setLoading] = useState(true);
  const [detailVisible, setDetailVisible] = useState(false);
  const [selectedClientId, setSelectedClientId] = useState<string | null>(null);
  const detailTimer = useRef<ReturnType<typeof setInterval>>();

  const fetchClients = useCallback(async () => {
    try {
      const data = await getClients();
      setClients(data);
    } catch {
      message.error('获取客户端列表失败');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchClients();
    const timer = setInterval(fetchClients, 5000);
    return () => clearInterval(timer);
  }, [fetchClients]);

  const handleStop = async (clientId: string) => {
    Modal.confirm({
      title: '确认停止',
      content: `确定要停止客户端 ${clientId} 吗？`,
      okText: '确定',
      cancelText: '取消',
      onOk: async () => {
        try {
          await stopClient(clientId);
          message.success('已发送停止指令');
          fetchClients();
        } catch {
          message.error('停止失败');
        }
      },
    });
  };

  const handleDetail = (clientId: string) => {
    setSelectedClientId(clientId);
    setDetailVisible(true);
  };

  const formatTime = (ts: number) => (ts ? dayjs(ts).format('YYYY-MM-DD HH:mm:ss') : '-');

  const columns: ColumnsType<ClientInfo> = [
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 80,
      render: (status: string) => {
        const info = statusMap[status] || { color: 'default', text: status };
        return <Badge status={info.color as any} text={info.text} />;
      },
    },
    { title: 'Client ID', dataIndex: 'clientId', key: 'clientId', ellipsis: true },
    { title: '主机名', dataIndex: 'hostname', key: 'hostname' },
    { title: 'IP', dataIndex: 'host', key: 'host', width: 140 },
    { title: '端口', dataIndex: 'port', key: 'port', width: 80 },
    {
      title: '当前任务',
      dataIndex: 'currentTaskId',
      key: 'currentTaskId',
      ellipsis: true,
      render: (id: string | null) => id || '-',
    },
    {
      title: '最后心跳',
      dataIndex: 'lastHeartbeat',
      key: 'lastHeartbeat',
      width: 180,
      render: (ts: number) => formatTime(ts),
    },
    {
      title: '操作',
      key: 'action',
      width: 180,
      render: (_, record) => (
        <Space>
          <Button size="small" icon={<EyeOutlined />} onClick={() => handleDetail(record.clientId)}>
            详情
          </Button>
          <Button
            size="small"
            danger
            icon={<StopOutlined />}
            onClick={() => handleStop(record.clientId)}
          >
            停止
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between' }}>
        <span>
          在线: <Tag color="green">{clients.filter((c) => c.status === 'ONLINE').length}</Tag>
          忙碌: <Tag color="orange">{clients.filter((c) => c.status === 'BUSY').length}</Tag>
          离线: <Tag color="red">{clients.filter((c) => c.status === 'OFFLINE').length}</Tag>
        </span>
        <Button icon={<ReloadOutlined />} onClick={fetchClients} loading={loading}>
          刷新
        </Button>
      </div>

      <Table
        rowKey="clientId"
        columns={columns}
        dataSource={clients}
        loading={loading}
        pagination={{ pageSize: 20 }}
      />

      <Modal
        title="客户端详情"
        open={detailVisible}
        onCancel={() => setDetailVisible(false)}
        footer={null}
        width={600}
      >
        {selectedClientId && (
          <ClientDetail clientId={selectedClientId} />
        )}
      </Modal>
    </div>
  );
};

// ── Client Detail sub-component (fetches single client) ──────
const ClientDetail: React.FC<{ clientId: string }> = ({ clientId }) => {
  const [info, setInfo] = useState<ClientInfo | null>(null);

  useEffect(() => {
    getClient(clientId)
      .then(setInfo)
      .catch(() => message.error('获取客户端详情失败'));
  }, [clientId]);

  if (!info) return null;

  const statusInfo = statusMap[info.status] || { color: 'default', text: info.status };

  return (
    <Descriptions bordered column={2} size="small">
      <Descriptions.Item label="Client ID">{info.clientId}</Descriptions.Item>
      <Descriptions.Item label="状态">
        <Badge status={statusInfo.color as any} text={statusInfo.text} />
      </Descriptions.Item>
      <Descriptions.Item label="主机名">{info.hostname}</Descriptions.Item>
      <Descriptions.Item label="IP">{info.host}</Descriptions.Item>
      <Descriptions.Item label="端口">{info.port}</Descriptions.Item>
      <Descriptions.Item label="当前任务">{info.currentTaskId || '-'}</Descriptions.Item>
      <Descriptions.Item label="注册时间">{dayjs(info.registerTime).format('YYYY-MM-DD HH:mm:ss')}</Descriptions.Item>
      <Descriptions.Item label="最后心跳">{dayjs(info.lastHeartbeat).format('YYYY-MM-DD HH:mm:ss')}</Descriptions.Item>
    </Descriptions>
  );
};

export default Clients;
