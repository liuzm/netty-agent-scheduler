import React from 'react';
import { Outlet, useNavigate, useLocation } from 'umi';
import {
  ProLayout,
  PageContainer,
  ProConfigProvider,
} from '@ant-design/pro-components';
import {
  DashboardOutlined,
  CloudServerOutlined,
  UnorderedListOutlined,
} from '@ant-design/icons';
import type { MenuDataItem } from '@ant-design/pro-components';

const menuData: MenuDataItem[] = [
  { path: '/dashboard', name: '仪表盘', icon: <DashboardOutlined /> },
  { path: '/clients', name: '客户端管理', icon: <CloudServerOutlined /> },
  { path: '/tasks', name: '任务管理', icon: <UnorderedListOutlined /> },
];

const BasicLayout: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();

  return (
    <ProConfigProvider>
      <ProLayout
        title="Agent调度系统"
        logo={false}
        layout="mix"
        route={{ routes: menuData }}
        location={location}
        onMenuHeaderClick={() => navigate('/')}
        menuItemRender={(item, dom) => (
          <a onClick={() => item.path && navigate(item.path)}>{dom}</a>
        )}
        fixSiderbar
        fixedHeader
      >
        <PageContainer>
          <Outlet />
        </PageContainer>
      </ProLayout>
    </ProConfigProvider>
  );
};

export default BasicLayout;
