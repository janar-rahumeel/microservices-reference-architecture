import { inject, Service } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

@Service()
export class NotificationService {
  private readonly matSnackBar: MatSnackBar = inject(MatSnackBar);

  public onSuccess(message: string): void {
    this.matSnackBar.open(message, undefined, {
      verticalPosition: 'top',
      panelClass: ['success-snackbar'],
    });
  }

  public onError(message: string): void {
    this.matSnackBar.open(message, undefined, {
      verticalPosition: 'top',
      panelClass: ['error-snackbar'],
    });
  }
}
