import { Pipe, PipeTransform } from '@angular/core';

/**
 * Backend enums are UPPER_SNAKE_CASE (Java convention); a few tracker fields
 * (actor_type, source, severity) are stored lowercase. This pipe is the single
 * place that turns either into readable UI text, so casing is consistent across
 * every screen instead of each component inventing its own formatting.
 *
 * "IN_PROGRESS" -> "In Progress"   "SEMI_AUTO" -> "Semi Auto"   "MANUAL" -> "Manual"
 * "ai" -> "AI"   "user" -> "User"   "pii_leak" -> "PII Leak"
 */
const ACRONYMS = new Set(['ai', 'pii', 'sla', 'csat', 'id']);

@Pipe({ name: 'formatEnum', standalone: true })
export class FormatEnumPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) {
      return '';
    }
    return value
      .split(/[_\s]+/)
      .filter(Boolean)
      .map((word) => this.formatWord(word))
      .join(' ');
  }

  private formatWord(word: string): string {
    const lower = word.toLowerCase();
    if (ACRONYMS.has(lower)) {
      return lower.toUpperCase();
    }
    return lower.charAt(0).toUpperCase() + lower.slice(1);
  }
}
