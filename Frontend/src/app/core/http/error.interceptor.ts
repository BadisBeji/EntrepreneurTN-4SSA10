import { HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { toApiError } from './api-error';
export const errorInterceptor: HttpInterceptorFn = (request, next) =>
  next(request).pipe(catchError((error) => throwError(() => toApiError(error))));
