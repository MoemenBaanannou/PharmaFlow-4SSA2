import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { OffresApiService } from '../api/offres-api.service';
import { ErreurAffichee, traduireErreur } from '../api/erreurs';
import { Disponibilite, Offre } from '../api/offres.models';
import { OidcAuthService } from '../auth/oidc-auth.service';
import { MessageErreurComponent } from '../ui/message-erreur.component';

@Component({
  selector: 'app-mes-offres',
  imports: [RouterLink, DecimalPipe, MessageErreurComponent],
  styleUrl: '../ui/supplier-ui.css',
  templateUrl: './mes-offres.component.html',
})
export class MesOffresComponent implements OnInit {
  private readonly api = inject(OffresApiService);
  protected readonly auth = inject(OidcAuthService);

  protected readonly offres = signal<Offre[]>([]);
  protected readonly chargement = signal(true);
  protected readonly erreur = signal<ErreurAffichee | null>(null);
  protected readonly succes = signal<string | null>(null);
  protected readonly enCours = signal<string | null>(null);
  protected readonly disponibilites = signal<Record<string, Disponibilite>>({});

  ngOnInit(): void {
    void this.charger();
  }

  async charger(): Promise<void> {
    const fournisseur = this.auth.fournisseurId();
    this.chargement.set(true);
    this.erreur.set(null);
    if (!fournisseur) {
      this.chargement.set(false);
      this.erreur.set({
        statut: -1, rechargerConseille: false, titre: 'Identite fournisseur absente',
        detail: 'Le jeton ne contient pas de fournisseur_id : demandez a l administrateur de lier votre compte Keycloak a votre fiche User Service.',
      });
      return;
    }
    try {
      this.offres.set(await firstValueFrom(this.api.parFournisseur(fournisseur)));
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.chargement.set(false);
    }
  }

  /**
   * Les listes n'ont pas d'ETag : on relit l'offre (GET avec ETag) juste avant l'action, puis on
   * envoie If-Match. Un 409/412 reste possible si l'offre change entre les deux et sera affiche.
   */
  async basculerActivation(offre: Offre): Promise<void> {
    await this.action(offre, async () => {
      const { etag } = await firstValueFrom(this.api.consulter(offre.id));
      const maj = await firstValueFrom(this.api.changerActivation(offre.id, etag, !offre.active));
      this.remplacer(maj.offre);
      return maj.offre.active ? 'Offre activee.' : 'Offre desactivee.';
    });
  }

  async supprimer(offre: Offre): Promise<void> {
    if (!confirm(`Supprimer l'offre du medicament ${offre.medicamentIdExterne} ? Cette action est definitive.`)) return;
    await this.action(offre, async () => {
      const { etag } = await firstValueFrom(this.api.consulter(offre.id));
      await firstValueFrom(this.api.supprimer(offre.id, etag));
      this.offres.update((liste) => liste.filter((o) => o.id !== offre.id));
      return 'Offre supprimee.';
    });
  }

  async verifierDisponibilite(offre: Offre, quantiteSaisie: string): Promise<void> {
    const quantite = Number(quantiteSaisie);
    if (!Number.isInteger(quantite) || quantite < 1) {
      this.erreur.set({ statut: -1, titre: 'Quantite invalide', detail: 'Saisissez un entier superieur ou egal a 1.', rechargerConseille: false });
      return;
    }
    await this.action(offre, async () => {
      const d = await firstValueFrom(this.api.disponibilite(offre.id, quantite));
      this.disponibilites.update((t) => ({ ...t, [offre.id]: d }));
      return null;
    });
  }

  private async action(offre: Offre, travail: () => Promise<string | null>): Promise<void> {
    this.enCours.set(offre.id);
    this.erreur.set(null);
    this.succes.set(null);
    try {
      this.succes.set(await travail());
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.enCours.set(null);
    }
  }

  private remplacer(offre: Offre): void {
    this.offres.update((liste) => liste.map((o) => (o.id === offre.id ? offre : o)));
    // L'offre a change : l'ancien resultat de disponibilite n'est plus fiable.
    this.disponibilites.update(({ [offre.id]: _ancien, ...reste }) => reste);
  }
}
