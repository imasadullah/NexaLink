import { Injectable } from '@angular/core';

type Clearer = () => void;

@Injectable({ providedIn: 'root' })
export class ClearStateService {
  private readonly clearers = new Set<Clearer>();

  register(clearer: Clearer): () => void {
    this.clearers.add(clearer);
    return () => this.clearers.delete(clearer);
  }

  clear(): void {
    for (const clear of this.clearers) clear();
  }
}
