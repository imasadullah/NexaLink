import { Directive, effect, inject, Input, TemplateRef, ViewContainerRef } from '@angular/core';
import { PermissionService } from '../core/permission.service';

@Directive({ selector: '[appHasPermission]', standalone: true })
export class PermissionDirective {
  private readonly permissions = inject(PermissionService);
  private readonly template = inject(TemplateRef<unknown>);
  private readonly container = inject(ViewContainerRef);
  private code = '';
  private visible = false;

  @Input() set appHasPermission(code: string) {
    this.code = code;
    this.render();
  }

  constructor() {
    effect(() => {
      this.permissions.permissions();
      this.render();
    });
  }

  private render(): void {
    const allowed = !!this.code && this.permissions.has(this.code);
    if (allowed === this.visible) return;
    this.visible = allowed;
    if (allowed) this.container.createEmbeddedView(this.template);
    else this.container.clear();
  }
}
