import { Component, inject, OnInit } from '@angular/core';
import { Router } from '@angular/router';

@Component({
    selector: 'mra-auth-callback',
    template: `<p role="status">Logging in/out ...</p>`,
})
export class AuthCallbackComponent implements OnInit {
    private readonly router: Router = inject(Router);

    public ngOnInit(): void {
        void this.router.navigate(['/']);
    }
}
