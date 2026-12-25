import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import { ProfileRequest, ProfileResponse, UserResponse } from '../../../core/auth/auth.models';
@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);
  private readonly url = inject(API_BASE_URL) + '/api/users/me';
  me() {
    return this.http.get<UserResponse>(this.url);
  }
  profile() {
    return this.http.get<ProfileResponse>(this.url + '/profile');
  }
  saveProfile(profile: ProfileRequest) {
    return this.http.put<ProfileResponse>(this.url + '/profile', profile);
  }
}
