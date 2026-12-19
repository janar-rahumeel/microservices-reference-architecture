import {Component, inject, OnInit} from '@angular/core';
import { RouterOutlet } from '@angular/router';
import {ErrorService} from "@core/error/error.service";
import {debounceTime} from "rxjs";
import {ApiError} from "@core/models/api-error.model";
import {NotificationService} from "@core/notification/notification.service";

@Component({
    selector: 'mra-app-root',
    imports: [RouterOutlet],
    template: '<router-outlet />',
})
export class AppComponent implements OnInit {

    private readonly errorService: ErrorService = inject(ErrorService);
    private readonly notificationService: NotificationService = inject(NotificationService);

    public ngOnInit(): void {
        this.errorService.globalErrors$.pipe(debounceTime(2000)).subscribe((apiError: ApiError): void => {
            const message: string = `[${apiError.id ?? 'UNKNOWN'}] ${apiError.message}`;
            this.notificationService.onError(message);
        });
    }

}
