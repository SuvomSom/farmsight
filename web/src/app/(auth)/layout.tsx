import { FarmPicture } from '@/components/farm-picture';

export default function AuthLayout({ children }: LayoutProps<'/'>) {
  return (
    <div className="auth">
      <FarmPicture />
      <main className="auth-main">
        <div className="auth-box">
          <p className="auth-brand">FarmSight</p>
          {children}
        </div>
      </main>
    </div>
  );
}
