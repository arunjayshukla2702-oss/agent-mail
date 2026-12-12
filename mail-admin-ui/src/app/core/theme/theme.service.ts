import { Injectable, signal } from '@angular/core';

/** Light/dark reader switch — toggles .dark on <html>, persisted per browser. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly dark = signal<boolean>(localStorage.getItem('gm.theme') === 'dark');

  constructor() {
    this.apply();
  }

  toggle(): void {
    this.dark.update((d) => !d);
    localStorage.setItem('gm.theme', this.dark() ? 'dark' : 'light');
    this.apply();
  }

  private apply(): void {
    document.documentElement.classList.toggle('dark', this.dark());
  }
}
