import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';
import { OffresApiService } from '../api/offres-api.service';
import { ErreurAffichee, traduireErreur } from '../api/erreurs';
import { Disponibilite, Offre } from '../api/offres.models';
import { OidcAuthService } from '../auth/oidc-auth.service';
import { MessageErreurComponent } from '../ui/message-erreur.component';

/**
 * Consultation des offres (pharmacien, administrateur, fournisseur) : lecture et disponibilite.
 * Aucune reservation depuis le navigateur : elle passe par Order Service.
 */
@Component({
  selector: 'app-catalogue-offres',
  imports: [FormsModule, DecimalPipe, RouterLink, MessageErreurComponent],
  styleUrl: '../ui/supplier-ui.css',
  templateUrl: './catalogue.component.html',
})
export class CatalogueComponent implements OnInit {
  private readonly api = inject(OffresApiService);
  protected readonly auth = inject(OidcAuthService);

  protected readonly offres = signal<Offre[]>([]);
  protected readonly chargement = signal(true);
  protected readonly erreur = signal<ErreurAffichee | null>(null);
  protected readonly disponibilites = signal<Record<string, Disponibilite>>({});
  protected readonly enCours = signal<string | null>(null);
  protected activesSeulement = true;
  protected medicament = '';

  ngOnInit(): void {
    void this.charger();
  }

  async charger(): Promise<void> {
    const filtre = this.medicament.trim();
    if (filtre && !/^[1-9]\d*$/.test(filtre)) {
      this.erreur.set({ statut: -1, titre: 'Filtre invalide', detail: "L'id du medicament est un entier positif.", rechargerConseille: false });
      return;
    }
    this.chargement.set(true);
    this.erreur.set(null);
    try {
      const requete: Observable<Offre[]> = filtre ? this.api.parMedicament(Number(filtre)) : this.api.lister(this.activesSeulement);
      const liste = await firstValueFrom(requete);
      this.offres.set(filtre && this.activesSeulement ? liste.filter((o) => o.active) : liste);
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.chargement.set(false);
    }
  }

  async verifier(offre: Offre, saisie: string): Promise<void> {
    const quantite = Number(saisie);
    if (!Number.isInteger(quantite) || quantite < 1) {
      this.erreur.set({ statut: -1, titre: 'Quantite invalide', detail: 'Saisissez un entier superieur ou egal a 1.', rechargerConseille: false });
      return;
    }
    this.enCours.set(offre.id);
    this.erreur.set(null);
    try {
      const d = await firstValueFrom(this.api.disponibilite(offre.id, quantite));
      this.disponibilites.update((t) => ({ ...t, [offre.id]: d }));
    } catch (e) {
      this.erreur.set(traduireErreur(e));
    } finally {
      this.enCours.set(null);
    }
  }

  protected estAMoi(offre: Offre): boolean {
    return offre.fournisseurUserId === this.auth.fournisseurId();
  }
}
