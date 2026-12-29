import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { TaskAgentResult } from '../shared/types'

interface Props {
  result: TaskAgentResult
}

export default function TextAgentResult({ result }: Props) {
  return (
    <div className="prose prose-invert prose-sm max-w-none text-fg-soft
      [&_h1]:text-sm [&_h1]:font-bold [&_h1]:text-fg [&_h1]:mt-2 [&_h1]:mb-1 [&_h1]:border-b [&_h1]:border-border [&_h1]:pb-1
      [&_h2]:text-xs [&_h2]:font-semibold [&_h2]:text-fg-soft [&_h2]:mt-2 [&_h2]:mb-1
      [&_h3]:text-xs [&_h3]:font-medium [&_h3]:text-fg-soft [&_h3]:mt-1 [&_h3]:mb-0.5
      [&_p]:my-1 [&_p]:leading-relaxed [&_p]:text-xs
      [&_ul]:my-1 [&_ul]:pl-4 [&_ul]:list-disc [&_ul]:text-xs
      [&_ol]:my-1 [&_ol]:pl-4 [&_ol]:list-decimal [&_ol]:text-xs
      [&_li]:my-0
      [&_code]:bg-bg-elevated [&_code]:text-accent [&_code]:px-1 [&_code]:rounded [&_code]:text-[10px]
      [&_pre]:bg-bg-elevated [&_pre]:p-2 [&_pre]:rounded [&_pre]:overflow-x-auto [&_pre]:my-1
      [&_pre_code]:bg-transparent [&_pre_code]:p-0
      [&_blockquote]:border-l-2 [&_blockquote]:border-accent [&_blockquote]:pl-2 [&_blockquote]:text-fg-muted [&_blockquote]:my-1
      [&_table]:border-collapse [&_table]:w-full [&_table]:my-1 [&_table]:text-[10px]
      [&_th]:border [&_th]:border-border [&_th]:px-2 [&_th]:py-1 [&_th]:bg-bg-elevated [&_th]:text-fg-soft [&_th]:font-semibold [&_th]:text-left
      [&_td]:border [&_td]:border-border [&_td]:px-2 [&_td]:py-1
      [&_a]:text-accent [&_a]:underline
      [&_strong]:text-fg [&_em]:text-fg-soft">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>
        {result.textContent ?? ''}
      </ReactMarkdown>
    </div>
  )
}
