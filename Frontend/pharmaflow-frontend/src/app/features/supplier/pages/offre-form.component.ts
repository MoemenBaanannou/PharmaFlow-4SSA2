import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { OffresApiService } from '../api/offres-api.service';
import { ErreurAffichee, traduireErreur } from '../api/erreurs';
import { Offre } from '../api/offres.models';
import { OidcAuthService } from '../auth/oidc-auth.service';
import { MessageErreurComponent } from '../ui/message-erreur.component';

/** Creation (sans id) ou modification (id dans l'URL) d'une offre, avec ETag/If-Match. */
@Component({
  selector: 'app-offre-form',
  imports: [ReactiveFormsModule, RouterLink, MessageErreurComponent],
  styleUrl: '../ui/supplier-ui.css',
  templateUrl: './offre-form.component.html',
})
export class OffreFormComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  /** Parametre de route :id (absent en creation). Lu sans withComponentInputBinding pour ne pas toucher app.config. */
  readonly id = signal(this.route.snapshot.paramMap.get('id') ?? undefined);
  /** ?creee=1 apres une creation reussie. */
  private readonly creee = this.route.snapshot.queryParamMap.has('creee');

  private readonly api = inject(OffresApiService);
  private readonly router = inject(Router);
  private readonly auth = inject(OidcAuthService);

  protected readonly modeModification = computed(() => !!this.id());
  protected readonly offre = signal<Offre | null>(null);
  protected readonly chargement = signal(false);
  protected readonly envoi = signal(false);
  protected readonly erreur = signal<ErreurAffichee | null>(null);
  protected readonly succes = signal<string | null>(null);
  private etag: string | null = null;

  /** Avertissement d'interface seulement : c'est Supplier qui refuse (403) une offre d'autrui. */
  protected readonly offreDAutrui = computed(() => {
    const o = this.offre();
    return !!o && o.fournisseurUserId !== this.auth.fournisseurId();
  });

  protected readonly formulaire = inject(NonNullableFormBuilder).group({
    medicamentIdExterne: [null as number | null, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],
    prixUnitaire: [null as number | null, [Validators.required, Validators.min(0.0001), Validators.pattern(/^\d{1,15}(\.\d{1,4})?$/)]],
    devise: ['TND', [Validators.required, Validators.pattern(/^[A-Z]{3}$/)]],
    quantiteDisponible: [null as number | null, [Validators.required, Validators.min(0), Validators.pattern(/^\d+$/)]],
  });

  ngOnInit(): void {
    if (this.creee) this.succes.set('Offre creee : le medicament a ete verifie dans Pharmacy Inventory.');
    if (this.modeModification()) void this.charger();
  }

  async charger(): Promise<void> {
    const id = this.id();
    if (!id) return;
    this.chargement.set(true);
    this.erreur.set(null);
    try {
      const { offre, etag } = await firstValueFrom(this.api.consulter(id));
      this.offre.set(offre);
      this.etag = etag;
      this.formulaire.setValue({
        medicamentIdExterne: offre.medicamentIdExterne,
        prixUnitaire: offre.prixUnitaire,
        devise: offre.devise,
        quantiteDisponible: offre.quantiteDisponible,
      });
      this.formulaire.controls.medicamentIdExterne.disable();
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.chargement.set(false);
    }
  }

  async enregistrer(): Promise<void> {
    this.formulaire.markAllAsTouched();
    if (this.formulaire.invalid) return;
    const v = this.formulaire.getRawValue();
    this.envoi.set(true);
    this.erreur.set(null);
    this.succes.set(null);
    try {
      const donnees = { prixUnitaire: Number(v.prixUnitaire), devise: v.devise, quantiteDisponible: Number(v.quantiteDisponible) };
      const id = this.id();
      if (id && this.etag) {
        const maj = await firstValueFrom(this.api.modifier(id, this.etag, donnees));
        this.offre.set(maj.offre);
        this.etag = maj.etag;
        this.succes.set('Offre enregistree.');
      } else {
        const cree = await firstValueFrom(this.api.creer({ ...donnees, medicamentIdExterne: Number(v.medicamentIdExterne) }));
        await this.router.navigate(['/supplier/offres', cree.offre.id, 'modifier'], { replaceUrl: true, queryParams: { creee: 1 } });
      }
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.envoi.set(false);
    }
  }

  protected invalide(champ: 'medicamentIdExterne' | 'prixUnitaire' | 'devise' | 'quantiteDisponible'): boolean {
    const c = this.formulaire.controls[champ];
    return c.invalid && (c.touched || c.dirty);
  }
}
