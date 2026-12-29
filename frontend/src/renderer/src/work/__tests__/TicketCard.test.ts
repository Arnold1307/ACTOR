import { describe, it, expect, vi } from 'vitest'

// Mock @dnd-kit/core — required by @dnd-kit/sortable, uses DOM APIs
vi.mock('@dnd-kit/core', () => ({
  DndContext: ({ children }: { children: React.ReactNode }) => children,
  useDroppable: () => ({ setNodeRef: vi.fn(), isOver: false }),
  useDraggable: () => ({ attributes: {}, listeners: {}, setNodeRef: vi.fn(), transform: null, transition: undefined, isDragging: false }),
  closestCenter: vi.fn(),
  PointerSensor: vi.fn(),
  useSensor: vi.fn(),
  useSensors: vi.fn(() => []),
  DragOverlay: () => null,
}))

// Mock @dnd-kit/sortable — relies on DOM measurement APIs not available in jsdom
vi.mock('@dnd-kit/sortable', () => ({
  useSortable: () => ({
    attributes: {},
    listeners: {},
    setNodeRef: vi.fn(),
    transform: null,
    transition: undefined,
    isDragging: false,
  }),
  SortableContext: ({ children }: { children: React.ReactNode }) => children,
  verticalListSortingStrategy: 'vertical-list',
  sortableKeyboardCoordinates: vi.fn(),
  arrayMove: vi.fn(),
}))

// Mock @dnd-kit/utilities
vi.mock('@dnd-kit/utilities', () => ({
  CSS: {
    Transform: {
      toString: () => '',
    },
  },
}))

describe('TicketCard', () => {
  it('can be imported without errors', async () => {
    const mod = await import('../TicketCard')
    expect(mod.default).toBeDefined()
    expect(typeof mod.default).toBe('function')
  })
})
