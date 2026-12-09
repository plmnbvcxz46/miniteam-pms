import { lazy, Suspense, useEffect, useState } from "react";
import { createHashRouter, RouterProvider, Navigate } from "react-router-dom";
import AccessProvider from "./stores/access/AccessProvider";
import { useAccess } from "./stores/access/useAccess";
import AuthProvider from "./stores/auth/AuthProvider";
import { useAuth } from "./stores/auth/useAuth";
import ConfigProvider from "./stores/config/ConfigProvider";
import IssueProvider from "./stores/issue/IssueProvider";
import ProjectProvider from "./stores/project/ProjectProvider";
import { LoginPage } from "./features/auth";
import Shell from "./layout/Shell";
import TaskProvider from "./stores/task/TaskProvider";
import DocumentProvider from "./stores/document/DocumentProvider";

/** 各页面按路由拆包，首屏只加载外壳和当前页 */
const router = createHashRouter([
  {
    path: "/",
    element: <Shell />,
    children: [
      { index: true, element: <Navigate to="/overview" replace /> },
      {
        path: "overview",
        lazy: () =>
          import("./features/overview").then((m) => ({
            Component: m.OverviewPage,
          })),
      },
      {
        path: "board",
        lazy: () =>
          import("./features/tasks").then((m) => ({ Component: m.BoardPage })),
      },
      {
        path: "board/task",
        lazy: () =>
          import("./features/tasks").then((m) => ({ Component: m.TaskPage })),
      },
      {
        path: "timeline",
        lazy: () =>
          import("./features/timeline").then((m) => ({
            Component: m.TimelinePage,
          })),
      },
      {
        path: "reports",
        lazy: () =>
          import("./features/reports").then((m) => ({
            Component: m.ReportsPage,
          })),
      },
      {
        path: "collab",
        lazy: () =>
          import("./features/collab").then((m) => ({
            Component: m.CollabPage,
          })),
      },
      {
        path: "documents",
        lazy: () =>
          import("./features/documents").then((m) => ({
            Component: m.DocumentsPage,
          })),
      },
      {
        path: "members",
        lazy: () =>
          import("./features/members").then((m) => ({
            Component: m.MembersPage,
          })),
      },
    ],
  },
]);

/**
 * 任务、文档的数据按当前项目从接口取。
 * 按项目 id 做 key，切换项目时整个重新加载
 */
function ProjectScope() {
  const { currentProject } = useAccess();
  return (
    <DocumentProvider key={currentProject?.id ?? 0}>
      <TaskProvider>
        <RouterProvider router={router} />
      </TaskProvider>
    </DocumentProvider>
  );
}

/** 没登录只显示登录页，登录后才挂上各页面的数据 */
function AuthGate() {
  const { me, loading } = useAuth();
  // 正在用 token 恢复登录：先别闪一下登录页
  if (loading) return null;
  if (!me) return <LoginPage />;
  return (
    <ProjectProvider>
      <IssueProvider>
        <AccessProvider>
          <ProjectScope />
        </AccessProvider>
      </IssueProvider>
    </ProjectProvider>
  );
}

const DevUiShowcasePage = import.meta.env.DEV
  ? lazy(() => import("./dev/UiShowcasePage"))
  : null;

function isDevUiPath(): boolean {
  const { pathname, hash } = window.location;
  return (
    pathname === "/dev/ui" ||
    pathname === "/dev/ui/" ||
    hash === "#/dev/ui" ||
    hash === "#/dev/ui/"
  );
}

/** 仅开发环境生效的免登录样式手册路由拦截（生产构建时被 import.meta.env.DEV 彻底排除） */
function DevUiGate({ children }: { children: React.ReactNode }) {
  const [showDevUi, setShowDevUi] = useState(isDevUiPath);

  useEffect(() => {
    const sync = () => setShowDevUi(isDevUiPath());
    window.addEventListener("hashchange", sync);
    window.addEventListener("popstate", sync);
    return () => {
      window.removeEventListener("hashchange", sync);
      window.removeEventListener("popstate", sync);
    };
  }, []);

  if (showDevUi && DevUiShowcasePage) {
    return (
      <Suspense fallback={null}>
        <DevUiShowcasePage />
      </Suspense>
    );
  }
  return <>{children}</>;
}

export default function App() {
  const app = (
    <AuthProvider>
      <ConfigProvider>
        <AuthGate />
      </ConfigProvider>
    </AuthProvider>
  );

  if (import.meta.env.DEV) {
    return <DevUiGate>{app}</DevUiGate>;
  }
  return app;
}
