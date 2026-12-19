import { Component, inject, Signal } from '@angular/core';
import { MatDividerModule } from '@angular/material/divider';
import { MatCardModule } from '@angular/material/card';
import { JsonPipe } from '@angular/common';
import { AuthService } from '@core/auth/auth.service';

@Component({
    selector: 'mra-authentication',
    templateUrl: './authentication.component.html',
    styleUrl: './authentication.component.scss',
    imports: [JsonPipe, MatCardModule, MatDividerModule],
})
export class AuthenticationComponent {
    private readonly isLoggedIn: Signal<boolean> = inject(AuthService).isLoggedIn;
    private readonly token: Signal<unknown> = inject(AuthService).token;
}
