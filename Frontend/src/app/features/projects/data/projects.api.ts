import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import {
  Dashboard,
  Project,
  ProjectRequest,
  RegenerateResult,
  Roadmap,
  Step,
  StepStatus,
} from './projects.models';
@Injectable({ providedIn: 'root' })
export class ProjectsApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL) + '/api';
  list() {
    return this.http.get<Project[]>(this.base + '/projects');
  }
  create(request: ProjectRequest) {
    return this.http.post<Project>(this.base + '/projects', request);
  }
  get(id: number) {
    return this.http.get<Project>(this.base + '/projects/' + id);
  }
  update(id: number, request: ProjectRequest) {
    return this.http.put<Project>(this.base + '/projects/' + id, request);
  }
  remove(id: number) {
    return this.http.delete<void>(this.base + '/projects/' + id);
  }
  roadmap(id: number) {
    return this.http.get<Roadmap>(this.base + '/projects/' + id + '/roadmap');
  }
  regenerate(id: number) {
    return this.http.post<RegenerateResult>(
      this.base + '/projects/' + id + '/roadmap/regenerate',
      {},
    );
  }
  dashboard(id: number) {
    return this.http.get<Dashboard>(this.base + '/projects/' + id + '/dashboard');
  }
  steps(id: number, status?: StepStatus) {
    return this.http.get<Step[]>(this.base + '/projects/' + id + '/steps', {
      params: status ? new HttpParams().set('status', status) : undefined,
    });
  }
  updateStatus(id: number, status: StepStatus) {
    return this.http.patch<Step>(this.base + '/steps/' + id + '/status', { status });
  }
}
