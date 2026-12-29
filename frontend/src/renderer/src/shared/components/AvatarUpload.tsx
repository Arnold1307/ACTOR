import { useRef, useState } from 'react'
import { Upload, Loader } from 'lucide-react'

interface Props {
  currentUrl?: string | null
  fallback: string
  onUpload: (file: File) => Promise<void>
  size?: 'sm' | 'md' | 'lg'
}

const SIZE = { sm: 'w-10 h-10 text-sm', md: 'w-16 h-16 text-lg', lg: 'w-24 h-24 text-2xl' }

export default function AvatarUpload({ currentUrl, fallback, onUpload, size = 'md' }: Props) {
  const inputRef = useRef<HTMLInputElement>(null)
  const [loading, setLoading] = useState(false)
  const [preview, setPreview] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function handleChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0]
    if (!file) return
    if (file.size > 5 * 1024 * 1024) { setError('Maximal 5 MB'); return }
    if (!file.type.startsWith('image/')) { setError('Nur Bilder erlaubt'); return }
    setError(null)
    setPreview(URL.createObjectURL(file))
    setLoading(true)
    try {
      await onUpload(file)
    } catch {
      setError('Upload fehlgeschlagen')
      setPreview(null)
    } finally {
      setLoading(false)
      if (inputRef.current) inputRef.current.value = ''
    }
  }

  const imgSrc = preview ?? currentUrl ?? null

  return (
    <div className="flex flex-col items-center gap-2">
      <button
        type="button"
        onClick={() => inputRef.current?.click()}
        disabled={loading}
        className={`relative ${SIZE[size]} rounded-full bg-accent flex items-center justify-center text-white font-semibold overflow-hidden group border-2 border-transparent hover:border-accent-hover transition-all`}
      >
        {imgSrc ? (
          <img src={imgSrc} alt="avatar" className="w-full h-full object-cover" />
        ) : (
          <span>{fallback}</span>
        )}
        <div className="absolute inset-0 bg-black/50 flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity">
          {loading ? <Loader size={16} className="animate-spin text-white" /> : <Upload size={16} className="text-white" />}
        </div>
      </button>
      <input ref={inputRef} type="file" accept="image/*" className="hidden" onChange={handleChange} />
      {error && <p className="text-xs text-status-red">{error}</p>}
    </div>
  )
}
