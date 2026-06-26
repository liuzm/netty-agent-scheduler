import React, { useEffect, useState, useCallback } from 'react';
import { useParams } from 'umi';
import { Table, Tag, Card, Spin, Button, message, Timeline } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { ReloadOutlined, ClockCircleOutlined } from '@ant-design/icons';
import { getTaskLogs } from '@/services/api';
import type { TaskExecution } from '@/services/api';
import dayjs from 'dayjs';

const statusColors: Record<string, string> = {
  SUCCESS:   'green',
  FAILED:    'red',
  CANCELLED: 'default',
  TIMEOUT:   'magenta',
  RUNNING:   'orange',
};
const statusLabels: Record<string, string> = {
  SUCCESS:   '成功',
  FAILED:    '失败',
  CANCELLED: '已取消',
  TIMEOUT:   '超时',
  RUNNING:   '执行中',
};

const TaskLogs: React.FC = () => {
  const { taskId } = useParams<{ taskId: string }>();
  const [logs, setLogs] = useState<TaskExecution[]>([]);
  const [loading, setLoading] = useState(true);
  const [viewMode, setViewMode] = useState<'table' | 'timeline'>('table');

  const fetchLogs = useCallback(async () => {
    if (!taskId) return;
    try {
      const data = await getTaskLogs(taskId);
      setLogs(data || []);
    } catch {
      message.error('获取任务日志失败');
    } finally {
      setLoading(false);
    }
  }, [taskId]);

  useEffect(() => {
    fetchLogs();
  }, [fetchLogs]);

  const duration = (start: number, end: number) => {
    if (!end || !start) return '-';
    const ms = end - start;
    if (ms < 1000) return `${ms}ms`;
    return `${(ms / 1000).toFixed(1)}s`;
  };

  const columns: ColumnsType<TaskExecution> = [
    { title: '执行 ID', dataIndex: 'executionId', key: 'executionId', ellipsis: true, width: 200 },
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 100,
      render: (s: string) => <Tag color={statusColors[s] || 'default'}>{statusLabels[s] || s}</Tag>,
    },
    { title: '客户端', dataIndex: 'clientId', key: 'clientId', ellipsis: true, width: 200 },
    {
      title: '开始时间',
      dataIndex: 'startTime',
      key: 'startTime',
      width: 180,
      render: (t: number) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '结束时间',
      dataIndex: 'endTime',
      key: 'endTime',
      width: 180,
      render: (t: number) => (t ? dayjs(t).format('YYYY-MM-DD HH:mm:ss') : '-'),
    },
    {
      title: '耗时',
      key: 'duration',
      width: 100,
      render: (_, r) => duration(r.startTime, r.endTime),
    },
    {
      title: '结果/错误',
      key: 'detail',
      ellipsis: true,
      render: (_, r) => r.errorMsg || r.result || '-',
    },
  ];

  const timelineItems = logs.map((log, idx) => ({
    color: statusColors[log.status] || 'gray',
    dot: statusLabels[log.status] === '成功' ? undefined : <ClockCircleOutlined />,
    children: (
      <div key={log.executionId}>
        <p>
          <Tag color={statusColors[log.status]}>{statusLabels[log.status]}</Tag>
          <strong>执行 #{idx + 1}</strong>
          <span style={{ marginLeft: 12, color: '#888', fontSize: 12 }}>
            {dayjs(log.startTime).format('MM-DD HH:mm:ss')}
          </span>
        </p>
        <p style={{ fontSize: 13 }}>
          <span style={{ color: '#888' }}>客户端:</span> {log.clientId}
          <span style={{ margin: '0 16px', color: '#888' }}>耗时:</span> {duration(log.startTime, log.endTime)}
        </p>
        {(log.errorMsg || log.result) && (
          <p style={{ fontSize: 12, color: '#666' }}>
            {log.errorMsg ? `错误: ${log.errorMsg}` : `结果: ${log.result}`}
          </p>
        )}
      </div>
    ),
  }));

  return (
    <div>
      <Card
        title={`任务执行日志 - ${taskId}`}
        extra={
          <div style={{ display: 'flex', gap: 8 }}>
            <Button
              size="small"
              onClick={() => setViewMode(viewMode === 'table' ? 'timeline' : 'table')}
            >
              {viewMode === 'table' ? '时间线视图' : '表格视图'}
            </Button>
            <Button icon={<ReloadOutlined />} onClick={fetchLogs} loading={loading} size="small">
              刷新
            </Button>
          </div>
        }
      >
        {loading ? (
          <div style={{ textAlign: 'center', padding: 60 }}><Spin size="large" /></div>
        ) : logs.length === 0 ? (
          <div style={{ textAlign: 'center', padding: 60, color: '#999' }}>暂无执行记录</div>
        ) : viewMode === 'table' ? (
          <Table
            rowKey="executionId"
            columns={columns}
            dataSource={logs}
            pagination={{ pageSize: 20 }}
            size="small"
          />
        ) : (
          <Timeline items={timelineItems} style={{ marginTop: 16 }} />
        )}
      </Card>
    </div>
  );
};

export default TaskLogs;
