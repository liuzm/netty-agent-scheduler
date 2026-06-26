import React, { useEffect, useState, useCallback } from 'react';
import {
  Table, Tag, Button, Space, Modal, Form, Input, Select,
  message,
} from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  PlusOutlined, ReloadOutlined, PlayCircleOutlined,
  StopOutlined, FileTextOutlined,
} from '@ant-design/icons';
import { useNavigate } from 'umi';
import { getTasks, createTask, startTask, stopTask, getTaskTemplates } from '@/services/api';
import type { TaskDef, CreateTaskReq, TaskTemplate } from '@/services/api';
import dayjs from 'dayjs';

const statusColors: Record<string, string> = {
  PENDING:   'blue',
  RUNNING:   'orange',
  SUCCESS:   'green',
  FAILED:    'red',
  CANCELLED: 'default',
  TIMEOUT:   'magenta',
};
const statusLabels: Record<string, string> = {
  PENDING:   '待执行',
  RUNNING:   '执行中',
  SUCCESS:   '成功',
  FAILED:    '失败',
  CANCELLED: '已取消',
  TIMEOUT:   '超时',
};
const priorityLabels: Record<number, string> = {
  0: '低',
  5: '普通',
  10: '高',
};

const Tasks: React.FC = () => {
  const navigate = useNavigate();
  const [tasks, setTasks] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [statusFilter, setStatusFilter] = useState<string | undefined>(undefined);
  const [createVisible, setCreateVisible] = useState(false);
  const [createLoading, setCreateLoading] = useState(false);
  const [templates, setTemplates] = useState<TaskTemplate[]>([]);
  const [selectedTemplate, setSelectedTemplate] = useState<string | undefined>(undefined);
  const [form] = Form.useForm();

  const fetchTasks = useCallback(async () => {
    try {
      const result = await getTasks({ status: statusFilter, page, size: pageSize });
      setTasks(result.items || []);
      setTotal(result.total || 0);
    } catch {
      message.error('获取任务列表失败');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page, pageSize]);

  useEffect(() => {
    fetchTasks();
    const timer = setInterval(fetchTasks, 8000);
    return () => clearInterval(timer);
  }, [fetchTasks]);

  const handleOpenCreate = async () => {
    setCreateVisible(true);
    try {
      const tmpls = await getTaskTemplates();
      setTemplates(tmpls);
    } catch {
      // templates are optional, don't block
    }
  };

  const handleTemplateSelect = (templateId: string | undefined) => {
    setSelectedTemplate(templateId);
    if (!templateId) {
      form.resetFields();
      return;
    }
    const tmpl = templates.find((t) => t.id === templateId);
    if (tmpl) {
      form.setFieldsValue({
        name: tmpl.defaultName,
        targetUrl: tmpl.targetUrl,
        config: tmpl.config,
        cron: tmpl.cron || undefined,
        priority: tmpl.priority,
      });
    }
  };

  const handleCreate = async () => {
    try {
      const values = await form.validateFields();
      setCreateLoading(true);
      const req: CreateTaskReq = { ...values, cron: values.cron || null };
      await createTask(req);
      message.success('任务创建成功');
      setCreateVisible(false);
      form.resetFields();
      fetchTasks();
    } catch (err: any) {
      if (err?.errorFields) return; // form validation
      message.error('创建失败');
    } finally {
      setCreateLoading(false);
    }
  };

  const handleStart = async (taskId: string) => {
    try {
      await startTask(taskId);
      message.success('任务已下发');
      fetchTasks();
    } catch (err: any) {
      message.error(err?.message || '启动失败');
    }
  };

  const handleStop = async (taskId: string) => {
    Modal.confirm({
      title: '确认停止',
      content: '确定要停止该任务吗？',
      onOk: async () => {
        await stopTask(taskId);
        message.success('已发送停止指令');
        fetchTasks();
      },
    });
  };

  const columns: ColumnsType<TaskDef> = [
    {
      title: '状态',
      dataIndex: 'status',
      key: 'status',
      width: 90,
      render: (s: string) => <Tag color={statusColors[s] || 'default'}>{statusLabels[s] || s}</Tag>,
    },
    { title: '任务名称', dataIndex: 'name', key: 'name', ellipsis: true },
    { title: '目标 URL', dataIndex: 'targetUrl', key: 'targetUrl', ellipsis: true },
    {
      title: '优先级',
      dataIndex: 'priority',
      key: 'priority',
      width: 80,
      render: (p: number) => (
        <Tag color={p >= 10 ? 'red' : p >= 5 ? 'orange' : 'default'}>
          {priorityLabels[p] || p}
        </Tag>
      ),
    },
    {
      title: '调度',
      dataIndex: 'cron',
      key: 'cron',
      width: 120,
      render: (cron: string | null) => cron || '立即执行',
    },
    {
      title: '创建时间',
      dataIndex: 'createTime',
      key: 'createTime',
      width: 170,
      render: (t: number) => dayjs(t).format('YYYY-MM-DD HH:mm:ss'),
    },
    {
      title: '操作',
      key: 'action',
      width: 240,
      render: (_, record) => (
        <Space>
          {record.status === 'PENDING' && (
            <Button size="small" type="primary" icon={<PlayCircleOutlined />} onClick={() => handleStart(record.taskId)}>
              执行
            </Button>
          )}
          {record.status === 'RUNNING' && (
            <Button size="small" danger icon={<StopOutlined />} onClick={() => handleStop(record.taskId)}>
              停止
            </Button>
          )}
          <Button
            size="small"
            icon={<FileTextOutlined />}
            onClick={() => navigate(`/task-logs/${record.taskId}`)}
          >
            日志
          </Button>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between' }}>
        <Space>
          <Select
            allowClear
            placeholder="按状态筛选"
            style={{ width: 140 }}
            value={statusFilter}
            onChange={(val) => { setStatusFilter(val); setPage(1); }}
            options={Object.entries(statusLabels).map(([k, v]) => ({ value: k, label: v }))}
          />
          <Button icon={<ReloadOutlined />} onClick={fetchTasks} loading={loading}>
            刷新
          </Button>
        </Space>
        <Button type="primary" icon={<PlusOutlined />} onClick={handleOpenCreate}>
          创建任务
        </Button>
      </div>

      <Table
        rowKey="taskId"
        columns={columns}
        dataSource={tasks}
        loading={loading}
        pagination={{
          current: page,
          pageSize,
          total,
          showSizeChanger: true,
          showTotal: (t) => `共 ${t} 条`,
          onChange: (p, ps) => { setPage(p); setPageSize(ps); },
        }}
      />

      {/* Create Task Modal */}
      <Modal
        title="创建新任务"
        open={createVisible}
        onCancel={() => { setCreateVisible(false); form.resetFields(); setSelectedTemplate(undefined); }}
        onOk={handleCreate}
        confirmLoading={createLoading}
        okText="创建"
        cancelText="取消"
      >
        <Form form={form} layout="vertical" style={{ marginTop: 16 }}>
          <Form.Item label="选择模板">
            <Select
              allowClear
              placeholder="可选: 选择一个模板快速填充"
              value={selectedTemplate}
              onChange={handleTemplateSelect}
              options={templates.map((t) => ({
                value: t.id,
                label: (
                  <span>
                    <strong>{t.name}</strong>
                    <span style={{ color: '#999', marginLeft: 8, fontSize: 12 }}>
                      {t.description}
                    </span>
                  </span>
                ),
              }))}
            />
          </Form.Item>
          <Form.Item name="name" label="任务名称" rules={[{ required: true, message: '请输入任务名称' }]}>
            <Input placeholder="例如: 新闻首页爬取" />
          </Form.Item>
          <Form.Item name="targetUrl" label="目标 URL" rules={[{ required: true, message: '请输入目标 URL' }]}>
            <Input placeholder="https://example.com" />
          </Form.Item>
          <Form.Item name="config" label="Agent配置 (JSON)">
            <Input.TextArea rows={4} placeholder='{"depth": 2, "delay": 1000}' />
          </Form.Item>
          <Form.Item name="cron" label="Cron 表达式 (可选)">
            <Input placeholder="0 */2 * * * (每2小时执行)" />
          </Form.Item>
          <Form.Item name="priority" label="优先级" initialValue={5}>
            <Select
              options={[
                { value: 0, label: '低' },
                { value: 5, label: '普通' },
                { value: 10, label: '高' },
              ]}
            />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default Tasks;
