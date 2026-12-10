import * as React from 'react';
import { Outlet } from 'react-router-dom';
import { TeacherTopNav } from './TeacherTopNav';

export function TeacherLayout() {
  React.useEffect(() => {
    document.documentElement.dataset.portal = 'teacher';
  }, []);

  return (
    <div className="min-h-screen bg-background text-foreground flex flex-col">
      <TeacherTopNav />
      <main className="mx-auto w-full max-w-[1440px] flex-1 px-4 sm:px-6 lg:px-8 py-6">
        <Outlet />
      </main>
    </div>
  );
}
