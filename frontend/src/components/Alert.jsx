const VARIANT_CLASS = {
  error: 'alert alert--bad',
  success: 'alert alert--ok',
  info: 'alert alert--info',
};

export default function Alert({ type = 'error', children }) {
  if (!children) {
    return null;
  }
  return (
    <div className={VARIANT_CLASS[type] || VARIANT_CLASS.error} role={type === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  );
}
