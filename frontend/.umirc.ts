import { defineConfig } from 'umi';

export default defineConfig({
  title: 'Agent调度管理系统',
  npmClient: 'npm',
  links: [{ rel: 'icon', href: '/favicon.ico' }],

  routes: [
    { path: '/', redirect: '/dashboard' },
    {
      path: '/',
      component: '@/layouts/BasicLayout',
      routes: [
        { path: '/dashboard', name: '仪表盘', icon: 'DashboardOutlined', component: './Dashboard' },
        { path: '/clients', name: '客户端管理', icon: 'CloudServerOutlined', component: './Clients' },
        { path: '/tasks', name: '任务管理', icon: 'UnorderedListOutlined', component: './Tasks' },
        { path: '/task-logs/:taskId', name: '任务日志', icon: 'FileTextOutlined', component: './TaskLogs', hideInMenu: true },
      ],
    },
  ],

  // Dev proxy: forward /api/* to backend
  proxy: {
    '/api': {
      target: 'http://127.0.0.1:8080',
      changeOrigin: true,
    },
  },

  // Ant Design theme
  theme: {
    'primary-color': '#1677ff',
  },
});
