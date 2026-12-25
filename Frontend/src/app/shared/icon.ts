import { Component, input } from '@angular/core';
import {
  LucideDynamicIcon,
  LucideArrowLeft,
  LucideArrowRight,
  LucideBuilding2,
  LucideCheck,
  LucideCircleAlert,
  LucideCircleCheck,
  LucideCompass,
  LucideEye,
  LucideEyeOff,
  LucideFolder,
  LucideHouse,
  LucideLogOut,
  LucideMenu,
  LucidePlus,
  LucideRefreshCw,
  LucideRoute,
  LucideSearch,
  LucideUserRound,
  LucideX,
} from '@lucide/angular';
const ICONS = {
  home: LucideHouse,
  folder: LucideFolder,
  route: LucideRoute,
  profile: LucideUserRound,
  warning: LucideCircleAlert,
  check: LucideCheck,
  success: LucideCircleCheck,
  arrow: LucideArrowRight,
  back: LucideArrowLeft,
  plus: LucidePlus,
  menu: LucideMenu,
  close: LucideX,
  eye: LucideEye,
  eyeOff: LucideEyeOff,
  logout: LucideLogOut,
  search: LucideSearch,
  refresh: LucideRefreshCw,
  compass: LucideCompass,
  building: LucideBuilding2,
} as const;
export type IconName = keyof typeof ICONS;
@Component({
  selector: 'app-icon',
  imports: [LucideDynamicIcon],
  template:
    '<svg [lucideIcon]="icons[name()]" [size]="size()" [strokeWidth]="1.75" aria-hidden="true" focusable="false"></svg>',
  host: { '[style.display]': '"inline-flex"', '[style.flex-shrink]': '"0"' },
})
export class AppIcon {
  readonly name = input<IconName>('compass');
  readonly size = input(20);
  protected readonly icons = ICONS;
}
