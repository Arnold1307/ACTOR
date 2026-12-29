import { ServiceStatus } from '../types'
import { useAppStore } from '../store/useAppStore'

function StatusDot({ status }: { status: ServiceStatus['status'] }) {
  const colors = {
    up: 'bg-status-green shadow-[0_0_6px_var(--color-status-green)]',
    degraded: 'bg-status-yellow shadow-[0_0_6px_var(--color-status-yellow)]',
    down: 'bg-status-red shadow-[0_0_6px_var(--color-status-red)]'
  }
  return <span className={`inline-block w-2.5 h-2.5 rounded-full shrink-0 ${colors[status]}`} />
}

export default function MonitoringWidget() {
  const services = useAppStore((s) => s.services)

  const allUp = services.every((s) => s.status === 'up')
  const anyDown = services.some((s) => s.status === 'down')

  return (
    <div className="bg-bg-surface rounded-xl border border-border p-4">
      <div className="flex items-center justify-between mb-3">
        <h3 className="text-sm font-semibold text-fg">Monitoring</h3>
        <span className={`text-xs font-medium px-2 py-0.5 rounded-full ${
          allUp ? 'bg-green-100/40 text-status-green' :
          anyDown ? 'bg-red-100/40 text-status-red' :
          'bg-yellow-100/40 text-status-yellow'
        }`}>
          {allUp ? 'Alles OK' : anyDown ? 'Probleme' : 'Degraded'}
        </span>
      </div>

      <div className="space-y-2">
        {services.map((service) => (
          <div key={service.id} className="flex items-center gap-2.5">
            <StatusDot status={service.status} />
            <span className="text-sm text-fg-soft flex-1 truncate">{service.name}</span>
            {service.responseTime && (
              <span className="text-xs text-fg-muted">{service.responseTime}ms</span>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}
