import { Injectable, NgZone, inject } from '@angular/core';
import { Observable, Subject } from 'rxjs';

/** WebSocket bridge for the /ws/inbox channel (§10.6 RealtimeService, §19.2). */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private readonly zone = inject(NgZone);
  private socket?: WebSocket;
  private readonly events = new Subject<{ type: string; payload: unknown }>();

  connectInbox(): Observable<{ type: string; payload: unknown }> {
    if (!this.socket) {
      const proto = location.protocol === 'https:' ? 'wss' : 'ws';
      this.socket = new WebSocket(`${proto}://${location.host}/ws/inbox`);
      this.socket.onmessage = (msg) => {
        try {
          const parsed = JSON.parse(msg.data);
          this.zone.run(() => this.events.next(parsed));
        } catch {
          /* ignore malformed frames */
        }
      };
      this.socket.onclose = () => (this.socket = undefined);
    }
    return this.events.asObservable();
  }
}
