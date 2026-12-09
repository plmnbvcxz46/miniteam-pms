export interface RichInlineSegment {
  type: "text" | "em" | "b";
  content: string;
}

/** 将字符串中的 <em> / <b> 解析为安全片段数组 */
export function parseRichInline(text: string): RichInlineSegment[] {
  if (!text) return [];
  const regex = /<(em|b)>(.*?)<\/\1>/g;
  const result: RichInlineSegment[] = [];
  let lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = regex.exec(text)) !== null) {
    if (match.index > lastIndex) {
      result.push({ type: "text", content: text.slice(lastIndex, match.index) });
    }
    result.push({ type: match[1] as "em" | "b", content: match[2] });
    lastIndex = regex.lastIndex;
  }

  if (lastIndex < text.length) {
    result.push({ type: "text", content: text.slice(lastIndex) });
  }
  return result;
}
