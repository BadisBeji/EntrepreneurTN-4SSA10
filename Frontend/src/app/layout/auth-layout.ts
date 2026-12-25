import { Component } from '@angular/core';
import { AppIcon } from '../shared/icon';
@Component({
  selector: 'app-auth-layout',
  imports: [AppIcon],
  template: `<div class="auth-frame">
    <aside class="auth-aside" aria-label="EntrepreneurTN">
      <a class="wordmark" href="/"
        ><span class="wordmark-mark"><app-icon name="compass" /></span>EntrepreneurTN</a
      >
      <div class="auth-aside-content">
        <div class="auth-aside-rule"></div>
        <h2>Un espace pour suivre votre projet</h2>
        <p>Retrouvez vos projets, leurs étapes et vos informations au même endroit.</p>
      </div>
    </aside>
    <main class="auth-main" id="main-content">
      <a class="wordmark auth-mobile-brand" href="/"
        ><span class="wordmark-mark"><app-icon name="compass" /></span>EntrepreneurTN</a
      >
      <div class="auth-form"><ng-content /></div>
    </main>
  </div>`,
})
export class AuthLayout {}
