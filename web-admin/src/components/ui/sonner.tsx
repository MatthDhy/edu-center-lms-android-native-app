import { Toaster as Sonner, type ToasterProps } from 'sonner';

export function Toaster(props: ToasterProps) {
  return (
    <Sonner
      position="top-right"
      richColors
      closeButton
      toastOptions={{
        classNames: {
          toast: 'font-sans border border-border bg-card text-foreground shadow-md',
          description: 'text-muted-foreground',
        },
      }}
      {...props}
    />
  );
}
