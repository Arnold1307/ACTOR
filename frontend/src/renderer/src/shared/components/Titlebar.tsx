import { Minus, Square, X, Menu } from 'lucide-react'
import PageHelp from './PageHelp'

interface TitlebarProps {
  onToggleSidebar: () => void
}

export default function Titlebar({ onToggleSidebar }: TitlebarProps) {
  return (
    <div className="titlebar-drag h-11 bg-bg-surface flex items-center justify-between border-b border-border select-none shrink-0">
      {/* Left — hamburger + logo */}
      <div className="flex items-center titlebar-no-drag">
        <button
          onClick={onToggleSidebar}
          className="w-10 h-10 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-elevated transition-colors"
          title="Toggle sidebar"
        >
          <Menu size={16} />
        </button>
        <div className="flex items-center gap-2 px-2">
          <div className="w-5 h-5 rounded bg-accent flex items-center justify-center text-white text-xs font-bold">A</div>
          <span className="text-fg-soft text-sm font-semibold">ACTOR</span>
        </div>
      </div>

      {/* Right — window controls */}
      <div className="titlebar-no-drag flex items-center">
        <PageHelp />
        <button
          onClick={() => window.electron.minimize()}
          className="w-10 h-10 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-elevated transition-colors"
          title="Minimize"
        >
          <Minus size={14} />
        </button>
        <button
          onClick={() => window.electron.maximize()}
          className="w-10 h-10 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-elevated transition-colors"
          title="Maximize"
        >
          <Square size={13} />
        </button>
        <button
          onClick={() => window.electron.close()}
          className="w-10 h-10 flex items-center justify-center text-fg-muted hover:text-white hover:bg-red-600 transition-colors"
          title="Close"
        >
          <X size={14} />
        </button>
      </div>
    </div>
  )
}
