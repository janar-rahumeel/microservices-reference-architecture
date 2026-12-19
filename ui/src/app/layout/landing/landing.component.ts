import { Component, inject, Signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatTabsModule } from '@angular/material/tabs';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '@core/auth/auth.service';

@Component({
    selector: 'mra-landing',
    templateUrl: './landing.component.html',
    styleUrl: './landing.component.scss',
    imports: [
        RouterLink,
        RouterLinkActive,
        RouterOutlet,
        MatToolbarModule,
        MatIconModule,
        MatButtonModule,
        MatTooltipModule,
        MatTabsModule,
    ],
})
export class LandingComponent {
    private readonly tabs: { title: string; url: string }[] = [
        { title: 'Authentication', url: '/authentication' },
        { title: 'Customers', url: '/customers' },
    ];
    private readonly isLoggedIn: Signal<boolean> = inject(AuthService).isLoggedIn;
    private readonly userName: Signal<string> = inject(AuthService).userName;

    private readonly authService: AuthService = inject(AuthService);

    private login(): void {
        this.authService.login();
    }

    private logout(): void {
        this.authService.logout();
    }
}
