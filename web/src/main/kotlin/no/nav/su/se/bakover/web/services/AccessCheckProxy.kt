package no.nav.su.se.bakover.web.services

import KunneIkkeLeggeTilVedtaksbrevvalgSøknad
import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import behandling.domain.Stønadsbehandling
import behandling.domain.fradrag.LeggTilFradragsgrunnlagRequest
import behandling.klage.domain.KlageId
import behandling.klage.domain.UprosessertKlageinstanshendelse
import behandling.revurdering.domain.bosituasjon.KunneIkkeLeggeTilBosituasjongrunnlagForRevurdering
import behandling.revurdering.domain.bosituasjon.LeggTilBosituasjonerForRevurderingCommand
import behandling.søknadsbehandling.domain.KunneIkkeStarteSøknadsbehandling
import behandling.søknadsbehandling.domain.bosituasjon.KunneIkkeLeggeTilBosituasjongrunnlag
import behandling.søknadsbehandling.domain.bosituasjon.LeggTilBosituasjonerCommand
import dokument.domain.Dokument
import dokument.domain.DokumentPdf
import dokument.domain.GenererDokumentCommand
import dokument.domain.KunneIkkeLageDokument
import dokument.domain.brev.BrevService
import dokument.domain.brev.Brevvalg
import dokument.domain.brev.FantIkkeDokument
import dokument.domain.brev.HentDokumenterForIdType
import dokument.domain.journalføring.Journalpost
import dokument.domain.journalføring.KunneIkkeHenteJournalposter
import no.nav.su.se.bakover.client.regoppslag.RegoppslagFeil
import no.nav.su.se.bakover.client.regoppslag.RegoppslagResponseDTO
import no.nav.su.se.bakover.common.UUID30
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.Saksnummer
import no.nav.su.se.bakover.common.domain.attestering.Attestering
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.domain.sak.Behandlingssammendrag
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.sak.SakInfoNy
import no.nav.su.se.bakover.common.domain.sak.Sakstype
import no.nav.su.se.bakover.common.domain.tid.FørsteDagIMåneden
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.journal.JournalpostId
import no.nav.su.se.bakover.common.persistence.SessionContext
import no.nav.su.se.bakover.common.persistence.TransactionContext
import no.nav.su.se.bakover.common.person.Fnr
import no.nav.su.se.bakover.common.tid.Tidspunkt
import no.nav.su.se.bakover.common.tid.YearRange
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.AlleredeGjeldendeSakForBruker
import no.nav.su.se.bakover.domain.Sak
import no.nav.su.se.bakover.domain.fritekst.Fritekst
import no.nav.su.se.bakover.domain.fritekst.FritekstDomain
import no.nav.su.se.bakover.domain.fritekst.FritekstFeil
import no.nav.su.se.bakover.domain.fritekst.FritekstHentDomain
import no.nav.su.se.bakover.domain.fritekst.FritekstService
import no.nav.su.se.bakover.domain.fritekst.FritekstType
import no.nav.su.se.bakover.domain.historisk.revurdering.HistoriskInfotrygdRevurderingId
import no.nav.su.se.bakover.domain.jobcontext.SendPåminnelseNyStønadsperiodeContext
import no.nav.su.se.bakover.domain.klage.AvsluttetKlage
import no.nav.su.se.bakover.domain.klage.AvvistKlage
import no.nav.su.se.bakover.domain.klage.FerdigstiltOmgjortKlage
import no.nav.su.se.bakover.domain.klage.IverksattAvvistKlage
import no.nav.su.se.bakover.domain.klage.Klage
import no.nav.su.se.bakover.domain.klage.KlageTilAttestering
import no.nav.su.se.bakover.domain.klage.KunneIkkeAvslutteKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeBekrefteKlagesteg
import no.nav.su.se.bakover.domain.klage.KunneIkkeFerdigstilleOmgjøringsKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeIverksetteAvvistKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeLeggeTilFritekstForAvvist
import no.nav.su.se.bakover.domain.klage.KunneIkkeOppdatereKlagebrev
import no.nav.su.se.bakover.domain.klage.KunneIkkeOppretteKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeOversendeKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeSendeKlageTilAttestering
import no.nav.su.se.bakover.domain.klage.KunneIkkeTolkeKlageinstanshendelse
import no.nav.su.se.bakover.domain.klage.KunneIkkeUnderkjenneKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeVilkårsvurdereKlage
import no.nav.su.se.bakover.domain.klage.KunneIkkeVurdereKlage
import no.nav.su.se.bakover.domain.klage.OpprettetKlage
import no.nav.su.se.bakover.domain.klage.OversendtKlage
import no.nav.su.se.bakover.domain.klage.TolketKlageinstanshendelse
import no.nav.su.se.bakover.domain.klage.VilkårsvurdertKlage
import no.nav.su.se.bakover.domain.klage.VurdertKlage
import no.nav.su.se.bakover.domain.klage.brev.KunneIkkeLageBrevutkast
import no.nav.su.se.bakover.domain.kontrollnotat.KontrollsamtaleNotat
import no.nav.su.se.bakover.domain.mottaker.FeilkoderMottaker
import no.nav.su.se.bakover.domain.mottaker.LagreMottaker
import no.nav.su.se.bakover.domain.mottaker.MottakerDomain
import no.nav.su.se.bakover.domain.mottaker.MottakerIdentifikator
import no.nav.su.se.bakover.domain.mottaker.MottakerService
import no.nav.su.se.bakover.domain.mottaker.OppdaterMottaker
import no.nav.su.se.bakover.domain.notat.Notat
import no.nav.su.se.bakover.domain.notat.NotatFeil
import no.nav.su.se.bakover.domain.notat.NotatMedVedlegg
import no.nav.su.se.bakover.domain.notat.NotatResponse
import no.nav.su.se.bakover.domain.notat.NotatService
import no.nav.su.se.bakover.domain.notat.NotatVedlegg
import no.nav.su.se.bakover.domain.notat.ReferanseType
import no.nav.su.se.bakover.domain.oppdrag.avstemming.Avstemming
import no.nav.su.se.bakover.domain.oppgave.OppdaterOppgaveInfo
import no.nav.su.se.bakover.domain.oppgave.OppgaveConfig
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.personhendelse.Personhendelse
import no.nav.su.se.bakover.domain.regulering.AvsluttetRegulering
import no.nav.su.se.bakover.domain.regulering.BleIkkeRegulert
import no.nav.su.se.bakover.domain.regulering.IverksattRegulering
import no.nav.su.se.bakover.domain.regulering.KunneIkkeAvslutte
import no.nav.su.se.bakover.domain.regulering.KunneIkkeHenteReguleringsgrunnlag
import no.nav.su.se.bakover.domain.regulering.KunneIkkeOppretteManuellRegulering
import no.nav.su.se.bakover.domain.regulering.KunneIkkeRegulereManuelt
import no.nav.su.se.bakover.domain.regulering.ManuellReguleringVisning
import no.nav.su.se.bakover.domain.regulering.ReguleringGrunnbeløpAutomatiskService
import no.nav.su.se.bakover.domain.regulering.ReguleringId
import no.nav.su.se.bakover.domain.regulering.ReguleringManuellService
import no.nav.su.se.bakover.domain.regulering.ReguleringOppsummering
import no.nav.su.se.bakover.domain.regulering.ReguleringSomKreverManuellBehandling
import no.nav.su.se.bakover.domain.regulering.ReguleringUnderBehandling
import no.nav.su.se.bakover.domain.regulering.Reguleringsvariant
import no.nav.su.se.bakover.domain.regulering.StartAutomatiskReguleringForInnsynCommand
import no.nav.su.se.bakover.domain.revurdering.AbstraktRevurdering
import no.nav.su.se.bakover.domain.revurdering.GjenopptaYtelseRevurdering
import no.nav.su.se.bakover.domain.revurdering.IverksattRevurdering
import no.nav.su.se.bakover.domain.revurdering.KunneIkkeAvslutteRevurdering
import no.nav.su.se.bakover.domain.revurdering.KunneIkkeLeggeTilVedtaksbrevvalg
import no.nav.su.se.bakover.domain.revurdering.OpprettetRevurdering
import no.nav.su.se.bakover.domain.revurdering.Revurdering
import no.nav.su.se.bakover.domain.revurdering.RevurderingId
import no.nav.su.se.bakover.domain.revurdering.StansAvYtelseRevurdering
import no.nav.su.se.bakover.domain.revurdering.UnderkjentRevurdering
import no.nav.su.se.bakover.domain.revurdering.attestering.KunneIkkeSendeRevurderingTilAttestering
import no.nav.su.se.bakover.domain.revurdering.attestering.SendTilAttesteringRequest
import no.nav.su.se.bakover.domain.revurdering.beregning.KunneIkkeBeregneOgSimulereRevurdering
import no.nav.su.se.bakover.domain.revurdering.brev.KunneIkkeForhåndsvarsle
import no.nav.su.se.bakover.domain.revurdering.brev.KunneIkkeLageBrevutkastForAvsluttingAvRevurdering
import no.nav.su.se.bakover.domain.revurdering.brev.KunneIkkeLageBrevutkastForRevurdering
import no.nav.su.se.bakover.domain.revurdering.brev.LeggTilBrevvalgRequest
import no.nav.su.se.bakover.domain.revurdering.gjenopptak.GjenopptaYtelseRequest
import no.nav.su.se.bakover.domain.revurdering.gjenopptak.GjenopptaYtelseService
import no.nav.su.se.bakover.domain.revurdering.gjenopptak.KunneIkkeIverksetteGjenopptakAvYtelseForRevurdering
import no.nav.su.se.bakover.domain.revurdering.gjenopptak.KunneIkkeSimulereGjenopptakAvYtelse
import no.nav.su.se.bakover.domain.revurdering.iverksett.KunneIkkeIverksetteRevurdering
import no.nav.su.se.bakover.domain.revurdering.oppdater.KunneIkkeOppdatereRevurdering
import no.nav.su.se.bakover.domain.revurdering.oppdater.OppdaterRevurderingCommand
import no.nav.su.se.bakover.domain.revurdering.opphør.AnnullerKontrollsamtaleVedOpphørService
import no.nav.su.se.bakover.domain.revurdering.opprett.KunneIkkeOppretteRevurdering
import no.nav.su.se.bakover.domain.revurdering.opprett.OpprettRevurderingCommand
import no.nav.su.se.bakover.domain.revurdering.retur.KunneIkkeReturnereRevurdering
import no.nav.su.se.bakover.domain.revurdering.service.RevurderingOgFeilmeldingerResponse
import no.nav.su.se.bakover.domain.revurdering.service.RevurderingService
import no.nav.su.se.bakover.domain.revurdering.stans.IverksettStansAvYtelseITransaksjonResponse
import no.nav.su.se.bakover.domain.revurdering.stans.KunneIkkeIverksetteStansYtelse
import no.nav.su.se.bakover.domain.revurdering.stans.KunneIkkeStanseYtelse
import no.nav.su.se.bakover.domain.revurdering.stans.StansYtelseRequest
import no.nav.su.se.bakover.domain.revurdering.stans.StansYtelseService
import no.nav.su.se.bakover.domain.revurdering.underkjenn.KunneIkkeUnderkjenneRevurdering
import no.nav.su.se.bakover.domain.revurdering.vilkår.formue.KunneIkkeLeggeTilFormuegrunnlag
import no.nav.su.se.bakover.domain.revurdering.vilkår.fradag.KunneIkkeLeggeTilFradragsgrunnlag
import no.nav.su.se.bakover.domain.revurdering.vilkår.uføre.KunneIkkeLeggeTilUføreVilkår
import no.nav.su.se.bakover.domain.revurdering.vilkår.utenlandsopphold.KunneIkkeLeggeTilUtenlandsopphold
import no.nav.su.se.bakover.domain.sak.FantIkkeSak
import no.nav.su.se.bakover.domain.sak.FeilVedHentingAvGjeldendeVedtaksdataForPeriode
import no.nav.su.se.bakover.domain.sak.JournalførOgSendOpplastetPdfSomBrevCommand
import no.nav.su.se.bakover.domain.sak.KunneIkkeHenteGjeldendeGrunnlagsdataForVedtak
import no.nav.su.se.bakover.domain.sak.KunneIkkeHenteGjeldendeVedtaksdata
import no.nav.su.se.bakover.domain.sak.KunneIkkeOppretteDokument
import no.nav.su.se.bakover.domain.sak.KunneIkkeOppretteSak
import no.nav.su.se.bakover.domain.sak.NySak
import no.nav.su.se.bakover.domain.sak.OpprettDokumentRequest
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.sak.fnr.KunneIkkeOppdatereFødselsnummer
import no.nav.su.se.bakover.domain.sak.fnr.OppdaterFødselsnummerPåSakCommand
import no.nav.su.se.bakover.domain.statistikk.Kode6Vurdering
import no.nav.su.se.bakover.domain.statistikk.SakStatistikkVisningsvalg
import no.nav.su.se.bakover.domain.søknad.LukkSøknadCommand
import no.nav.su.se.bakover.domain.søknad.Søknad
import no.nav.su.se.bakover.domain.søknad.søknadinnhold.SøknadInnhold
import no.nav.su.se.bakover.domain.søknadsbehandling.BeregnetSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.IverksattSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.LukketSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SimulertSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.Søknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingId
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingService
import no.nav.su.se.bakover.domain.søknadsbehandling.SøknadsbehandlingTilAttestering
import no.nav.su.se.bakover.domain.søknadsbehandling.UnderkjentSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.VilkårsvurdertSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.brev.utkast.BrevutkastForSøknadsbehandlingCommand
import no.nav.su.se.bakover.domain.søknadsbehandling.brev.utkast.KunneIkkeGenerereBrevutkastForSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.grunnlag.KunneIkkeLeggeTilSkattegrunnlag
import no.nav.su.se.bakover.domain.søknadsbehandling.grunnlag.SøknadsbehandlingSkatt
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksattSøknadsbehandlingResponse
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksettSøknadsbehandlingCommand
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.IverksettSøknadsbehandlingService
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.KunneIkkeIverksetteSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.OpprettKontrollsamtaleVedNyStønadsperiodeService
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.AvslagSøknadCmd
import no.nav.su.se.bakover.domain.søknadsbehandling.iverksett.avslå.KunneIkkeAvslåSøknad
import no.nav.su.se.bakover.domain.søknadsbehandling.retur.KunneIkkeReturnereSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.simuler.KunneIkkeSimulereBehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.tilAttestering.KunneIkkeSendeSøknadsbehandlingTilAttestering
import no.nav.su.se.bakover.domain.søknadsbehandling.underkjenn.KunneIkkeUnderkjenneSøknadsbehandling
import no.nav.su.se.bakover.domain.søknadsbehandling.vilkår.KunneIkkeLeggeTilVilkår
import no.nav.su.se.bakover.domain.vedtak.GjeldendeVedtaksdata
import no.nav.su.se.bakover.domain.vedtak.InnvilgetForMåned
import no.nav.su.se.bakover.domain.vedtak.KunneIkkeFerdigstilleVedtak
import no.nav.su.se.bakover.domain.vedtak.SakerMedVedtakForFrikort
import no.nav.su.se.bakover.domain.vilkår.familiegjenforening.LeggTilFamiliegjenforeningRequest
import no.nav.su.se.bakover.domain.vilkår.fastopphold.KunneIkkeLeggeFastOppholdINorgeVilkår
import no.nav.su.se.bakover.domain.vilkår.fastopphold.LeggTilFastOppholdINorgeRequest
import no.nav.su.se.bakover.domain.vilkår.flyktning.KunneIkkeLeggeTilFlyktningVilkår
import no.nav.su.se.bakover.domain.vilkår.flyktning.LeggTilFlyktningVilkårRequest
import no.nav.su.se.bakover.domain.vilkår.formue.LeggTilFormuevilkårRequest
import no.nav.su.se.bakover.domain.vilkår.institusjonsopphold.KunneIkkeLeggeTilInstitusjonsoppholdVilkår
import no.nav.su.se.bakover.domain.vilkår.institusjonsopphold.LeggTilInstitusjonsoppholdVilkårRequest
import no.nav.su.se.bakover.domain.vilkår.lovligopphold.KunneIkkeLeggetilLovligOppholdVilkårForSøknadsbehandling
import no.nav.su.se.bakover.domain.vilkår.lovligopphold.LeggTilLovligOppholdRequest
import no.nav.su.se.bakover.domain.vilkår.opplysningsplikt.KunneIkkeLeggeTilOpplysningsplikt
import no.nav.su.se.bakover.domain.vilkår.opplysningsplikt.LeggTilOpplysningspliktRequest
import no.nav.su.se.bakover.domain.vilkår.oppmøte.KunneIkkeLeggeTilPersonligOppmøteVilkårForRevurdering
import no.nav.su.se.bakover.domain.vilkår.oppmøte.KunneIkkeLeggeTilPersonligOppmøteVilkårForSøknadsbehandling
import no.nav.su.se.bakover.domain.vilkår.oppmøte.LeggTilPersonligOppmøteVilkårRequest
import no.nav.su.se.bakover.domain.vilkår.pensjon.KunneIkkeLeggeTilPensjonsVilkår
import no.nav.su.se.bakover.domain.vilkår.pensjon.LeggTilPensjonsVilkårRequest
import no.nav.su.se.bakover.domain.vilkår.uføre.LeggTilUførevurderingerRequest
import no.nav.su.se.bakover.domain.vilkår.utenlandsopphold.LeggTilFlereUtenlandsoppholdRequest
import no.nav.su.se.bakover.kontrollsamtale.domain.Kontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.KontrollsamtaleDriftOversikt
import no.nav.su.se.bakover.kontrollsamtale.domain.KontrollsamtaleDriftOversiktService
import no.nav.su.se.bakover.kontrollsamtale.domain.KontrollsamtaleService
import no.nav.su.se.bakover.kontrollsamtale.domain.Kontrollsamtaler
import no.nav.su.se.bakover.kontrollsamtale.domain.UtløptFristForKontrollsamtaleService
import no.nav.su.se.bakover.kontrollsamtale.domain.annuller.KunneIkkeAnnullereKontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.hent.KunneIkkeHenteKontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.kontrollnotat.KontrollsamtaleNotatService
import no.nav.su.se.bakover.kontrollsamtale.domain.oppdater.innkallingsmåned.KunneIkkeOppdatereInnkallingsmånedPåKontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.oppdater.innkallingsmåned.OppdaterInnkallingsmånedPåKontrollsamtaleCommand
import no.nav.su.se.bakover.kontrollsamtale.domain.oppdater.status.KunneIkkeOppdatereStatusPåKontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.oppdater.status.OppdaterStatusPåKontrollsamtaleCommand
import no.nav.su.se.bakover.kontrollsamtale.domain.opprett.KanIkkeOppretteKontrollsamtale
import no.nav.su.se.bakover.kontrollsamtale.domain.opprett.OpprettKontrollsamtaleCommand
import no.nav.su.se.bakover.kontrollsamtale.infrastructure.setup.KontrollsamtaleSetup
import no.nav.su.se.bakover.oppgave.domain.KunneIkkeOppdatereOppgave
import no.nav.su.se.bakover.oppgave.domain.OppgaveHttpKallResponse
import no.nav.su.se.bakover.service.SendPåminnelserOmNyStønadsperiodeService
import no.nav.su.se.bakover.service.avstemming.AvstemmingFeilet
import no.nav.su.se.bakover.service.avstemming.AvstemmingService
import no.nav.su.se.bakover.service.klage.AdresseServiceFeil
import no.nav.su.se.bakover.service.klage.JournalpostAdresseService
import no.nav.su.se.bakover.service.klage.KlageService
import no.nav.su.se.bakover.service.klage.KlageVurderingerRequest
import no.nav.su.se.bakover.service.klage.KlageinstanshendelseService
import no.nav.su.se.bakover.service.klage.NyKlageRequest
import no.nav.su.se.bakover.service.klage.UnderkjennKlageRequest
import no.nav.su.se.bakover.service.klage.VurderKlagevilkårCommand
import no.nav.su.se.bakover.service.nøkkeltall.NøkkeltallService
import no.nav.su.se.bakover.service.personhendelser.DryrunResult
import no.nav.su.se.bakover.service.personhendelser.PersonhendelseService
import no.nav.su.se.bakover.service.regoppslag.RegoppslagServiceInterface
import no.nav.su.se.bakover.service.statistikk.FritekstAvslagService
import no.nav.su.se.bakover.service.statistikk.ResendStatistikkhendelserService
import no.nav.su.se.bakover.service.statistikk.SakStatistikkBigQueryService
import no.nav.su.se.bakover.service.statistikk.SakstatistikkSvar
import no.nav.su.se.bakover.service.statistikk.StatistikkVisningService
import no.nav.su.se.bakover.service.statistikk.StønadStatistikkJobService
import no.nav.su.se.bakover.service.statistikk.StønadstatistikkSvar
import no.nav.su.se.bakover.service.statistikk.SøknadStatistikkService
import no.nav.su.se.bakover.service.søknad.AvslåSøknadManglendeDokumentasjonService
import no.nav.su.se.bakover.service.søknad.FantIkkeSøknad
import no.nav.su.se.bakover.service.søknad.KunneIkkeLageSøknadPdf
import no.nav.su.se.bakover.service.søknad.KunneIkkeOppretteSøknad
import no.nav.su.se.bakover.service.søknad.OpprettManglendeJournalpostOgOppgaveOgSøknadsbehandlingResultat
import no.nav.su.se.bakover.service.søknad.SøknadService
import no.nav.su.se.bakover.service.søknad.lukk.LukkSøknadService
import no.nav.su.se.bakover.service.søknadsbehandling.SøknadsbehandlingServices
import no.nav.su.se.bakover.vedtak.application.FerdigstillVedtakService
import no.nav.su.se.bakover.vedtak.application.NySøknadCommandOmgjøring
import no.nav.su.se.bakover.vedtak.application.VedtakService
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragsSjekkFeil
import no.nav.su.se.bakover.web.services.fradragssjekken.FradragsjobbenService
import nøkkeltall.domain.NøkkeltallPerSakstype
import person.domain.BorPåAdresse
import person.domain.KunneIkkeHenteBorPåAdresse
import person.domain.KunneIkkeHentePerson
import person.domain.Person
import person.domain.PersonMedSkjermingOgKontaktinfo
import person.domain.PersonRepo
import person.domain.PersonService
import person.domain.PersonerOgSakstype
import tilbakekreving.domain.TilbakekrevingsbehandlingId
import tilbakekreving.domain.TilbakekrevingsbehandlingRepo
import vedtak.domain.KunneIkkeStarteNySøknadsbehandling
import vedtak.domain.Stønadsvedtak
import vedtak.domain.Vedtak
import vedtak.domain.VedtakSomKanRevurderes
import vilkår.inntekt.domain.grunnlag.Fradragsgrunnlag
import vilkår.skatt.application.FrioppslagSkattRequest
import vilkår.skatt.application.KunneIkkeGenerereSkattePdfOgJournalføre
import vilkår.skatt.application.KunneIkkeHenteOgLagePdfAvSkattegrunnlag
import vilkår.skatt.application.SkatteService
import vilkår.skatt.domain.Skattegrunnlag
import vilkår.uføre.domain.Uføregrunnlag
import vilkår.vurderinger.domain.GrunnlagsdataOgVilkårsvurderinger
import økonomi.application.utbetaling.UtbetalingService
import økonomi.domain.Fagområde
import økonomi.domain.kvittering.Kvittering
import økonomi.domain.simulering.ForskjellerMellomUtbetalingOgSimulering
import økonomi.domain.simulering.SimuleringFeilet
import økonomi.domain.utbetaling.KunneIkkeKlaregjøreUtbetaling
import økonomi.domain.utbetaling.Utbetaling
import økonomi.domain.utbetaling.UtbetalingFeilet
import økonomi.domain.utbetaling.UtbetalingKlargjortForOversendelse
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlin.reflect.KClass

open class AccessCheckProxy(
    private val personRepo: PersonRepo,
    private val services: Services,
    private val tilbakekrevingsbehandlingRepo: TilbakekrevingsbehandlingRepo,
) {
    // TODO: må finne en måte å definere services uten at de må i accessproxy ikke alle services skal være i en route
    fun proxy(): Services {
        return Services(
            avstemming = object : AvstemmingService {
                override fun grensesnittsavstemming(fagområde: Fagområde): Either<AvstemmingFeilet, Avstemming.Grensesnittavstemming> {
                    return services.avstemming.grensesnittsavstemming(fagområde)
                }

                override fun grensesnittsavstemming(
                    fraOgMed: Tidspunkt,
                    tilOgMed: Tidspunkt,
                    fagområde: Fagområde,
                ): Either<AvstemmingFeilet, Avstemming.Grensesnittavstemming> {
                    return services.avstemming.grensesnittsavstemming(fraOgMed, tilOgMed, fagområde)
                }

                override fun konsistensavstemming(
                    løpendeFraOgMed: LocalDate,
                    fagområde: Fagområde,
                ): Either<AvstemmingFeilet, Avstemming.Konsistensavstemming.Ny> {
                    return services.avstemming.konsistensavstemming(løpendeFraOgMed, fagområde)
                }

                override fun konsistensavstemmingUtførtForOgPåDato(dato: LocalDate, fagområde: Fagområde): Boolean {
                    return services.avstemming.konsistensavstemmingUtførtForOgPåDato(dato, fagområde)
                }
            },
            utbetaling = object : UtbetalingService {

                override fun hentUtbetalingerForSakId(sakId: UUID) = kastKanKunKallesFraAnnenService()

                override fun oppdaterMedKvittering(
                    utbetalingId: UUID30,
                    kvittering: Kvittering,
                    sessionContext: SessionContext?,
                ) = kastKanKunKallesFraAnnenService()

                override fun simulerUtbetaling(
                    utbetalingForSimulering: Utbetaling.UtbetalingForSimulering,
                ): Either<SimuleringFeilet, Utbetaling.SimulertUtbetaling> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun klargjørUtbetaling(
                    utbetaling: Utbetaling.SimulertUtbetaling,
                    transactionContext: TransactionContext,
                ): Either<KunneIkkeKlaregjøreUtbetaling, UtbetalingKlargjortForOversendelse<UtbetalingFeilet.Protokollfeil>> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentGjeldendeUtbetaling(
                    sakId: UUID,
                    forDato: LocalDate,
                ) = kastKanKunKallesFraAnnenService()

                override fun sendUkvittertUtbetaling(utbetalingId: UUID30) = kastKanKunKallesFraAnnenService()
            },
            sak = object : SakService {
                override fun hentSak(sakId: UUID): Either<FantIkkeSak, Sak> {
                    assertHarTilgangTilSak(sakId)

                    return services.sak.hentSak(sakId)
                }

                override fun hentSak(sakId: UUID, sessionContext: SessionContext): Either<FantIkkeSak, Sak> {
                    return services.sak.hentSak(sakId, sessionContext)
                }

                override fun hentSaker(fnr: Fnr): Either<FantIkkeSak, List<Sak>> {
                    return services.sak.hentSaker(fnr).also {
                        it.map { saker -> saker.map { sak -> assertHarTilgangTilSak(sak.id) } }
                    }
                }

                override fun hentSak(fnr: Fnr, type: Sakstype): Either<FantIkkeSak, Sak> {
                    // Siden vi også vil kontrollere på EPS må vi hente ut saken først
                    // og sjekke på hele den (i stedet for å gjøre assertHarTilgangTilPerson(fnr))
                    return services.sak.hentSak(fnr, type).also {
                        it.map { sak -> assertHarTilgangTilSak(sak.id) }
                    }
                }

                override fun hentSak(saksnummer: Saksnummer): Either<FantIkkeSak, Sak> {
                    return services.sak.hentSak(saksnummer).also {
                        it.map { sak -> assertHarTilgangTilSak(sak.id) }
                    }
                }

                override fun hentSakHvisFinnes(fnr: Fnr, type: Sakstype): Sak? {
                    return services.sak.hentSakHvisFinnes(fnr, type).also { sak ->
                        sak?.let { assertHarTilgangTilSak(sak.id) }
                    }
                }

                override fun hentSakForUtbetalingId(utbetalingId: UUID30) = kastKanKunKallesFraAnnenService()

                override fun hentGjeldendeVedtaksdata(
                    sakId: UUID,
                    periode: Periode,
                ): Either<KunneIkkeHenteGjeldendeVedtaksdata, GjeldendeVedtaksdata?> {
                    assertHarTilgangTilSak(sakId)
                    return services.sak.hentGjeldendeVedtaksdata(sakId, periode)
                }

                override fun historiskGrunnlagForVedtaketsPeriode(
                    sakId: UUID,
                    vedtakId: UUID,
                ): Either<KunneIkkeHenteGjeldendeGrunnlagsdataForVedtak, GjeldendeVedtaksdata> {
                    assertHarTilgangTilSak(sakId)
                    return services.sak.historiskGrunnlagForVedtaketsPeriode(
                        sakId = sakId,
                        vedtakId = vedtakId,
                    )
                }

                override fun hentSakInfo(sakId: UUID): Either<FantIkkeSak, SakInfo> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentSakInfoMedSaksnummer(saksnummer: Saksnummer): Either<FantIkkeSak, SakInfo> {
                    // Brukes per nå kun fra driftside
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentSakForRevurdering(revurderingId: RevurderingId): Sak {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.sak.hentSakForRevurdering(revurderingId)
                }

                override fun hentSakForRevurdering(revurderingId: RevurderingId, sessionContext: SessionContext): Sak {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentSakForSøknadsbehandling(søknadsbehandlingId: SøknadsbehandlingId): Sak {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentSakForVedtak(vedtakId: UUID): Sak? {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentSakForSøknad(søknadId: UUID): Either<FantIkkeSak, Sak> {
                    assertHarTilgangTilSøknad(søknadId)
                    return services.sak.hentSakForSøknad(søknadId)
                }

                override fun genererFritekstbrevPåSak(request: OpprettDokumentRequest): Either<KunneIkkeOppretteDokument, Dokument.UtenMetadata> {
                    assertHarTilgangTilSak(request.sakId)
                    return services.sak.genererFritekstbrevPåSak(request)
                }

                override fun genererLagreOgSendFritekstbrevPåSak(request: OpprettDokumentRequest): Either<KunneIkkeOppretteDokument, Dokument.MedMetadata> {
                    assertHarTilgangTilSak(request.sakId)
                    return services.sak.genererLagreOgSendFritekstbrevPåSak(request)
                }

                override fun lagreOgSendOpplastetPdfPåSak(request: JournalførOgSendOpplastetPdfSomBrevCommand): Dokument.MedMetadata {
                    assertHarTilgangTilSak(request.sakId)
                    return services.sak.lagreOgSendOpplastetPdfPåSak(request)
                }

                override fun hentAlleJournalposter(sakId: UUID): Either<KunneIkkeHenteJournalposter, List<Journalpost>> {
                    assertHarTilgangTilSak(sakId)
                    return services.sak.hentAlleJournalposter(sakId)
                }

                override fun oppdaterFødselsnummer(command: OppdaterFødselsnummerPåSakCommand): Either<KunneIkkeOppdatereFødselsnummer, Sak> {
                    assertHarTilgangTilSak(command.sakId)
                    return services.sak.oppdaterFødselsnummer(command)
                }

                override fun hentSakIdSaksnummerOgFnrForAlleSakerNyesteFørst() = kastKanKunKallesFraAnnenService()
                override fun hentEpsSakForBrukersSak(sakId: UUID): SakInfo? {
                    assertHarTilgangTilSak(sakId)
                    return services.sak.hentEpsSakForBrukersSak(sakId)
                }

                override fun hentSakInfoPåFnr(fnr: Fnr): List<SakInfo> {
                    return services.sak.hentSakInfoPåFnr(fnr).also { sakInfo ->
                        sakInfo.forEach { assertHarTilgangTilSak(it.sakId) }
                    }
                }

                override fun opprettSakForSøknad(sak: NySak) {
                    assertHarTilgangTilPerson(sak.fnr, sak.søknad.type)

                    return services.sak.opprettSakForSøknad(sak)
                }

                override fun opprettSak(sak: SakInfoNy): Either<KunneIkkeOppretteSak, SakInfo> {
                    assertHarTilgangTilPerson(sak.fnr, sak.type)

                    return services.sak.opprettSak(sak)
                }

                override fun hentÅpneBehandlingerForAlleSaker(): List<Behandlingssammendrag> {
                    // vi gjør ikke noe assert fordi vi ikke sender noe sensitiv info.
                    // Samtidig som at dem går gjennom hentSak() når de skal saksbehandle?
                    return services.sak.hentÅpneBehandlingerForAlleSaker()
                }

                override fun hentFerdigeBehandlingerForAlleSaker(): List<Behandlingssammendrag> {
                    return services.sak.hentFerdigeBehandlingerForAlleSaker()
                }

                override fun hentAlleredeGjeldendeSakForBruker(
                    fnr: Fnr,
                    sakstype: Sakstype,
                ): AlleredeGjeldendeSakForBruker {
                    assertHarTilgangTilPerson(fnr, sakstype)
                    return services.sak.hentAlleredeGjeldendeSakForBruker(fnr, sakstype)
                }
            },
            søknad = object : SøknadService {
                override fun nySøknad(
                    søknadInnhold: SøknadInnhold,
                    identBruker: NavIdentBruker,
                ): Either<KunneIkkeOppretteSøknad, Pair<Saksnummer, Søknad>> {
                    listOfNotNull(
                        søknadInnhold.personopplysninger.fnr,
                        søknadInnhold.boforhold.ektefellePartnerSamboer?.fnr,
                    ).distinct().forEach {
                        assertHarTilgangTilPerson(it, søknadInnhold.type())
                    }

                    return services.søknad.nySøknad(søknadInnhold, identBruker)
                }

                override fun persisterSøknad(
                    søknad: Søknad.Journalført.MedOppgave.Lukket,
                    sessionContext: SessionContext,
                ) = kastKanKunKallesFraAnnenService()

                override fun hentSøknad(søknadId: UUID): Either<FantIkkeSøknad, Søknad> {
                    assertHarTilgangTilSøknad(søknadId)

                    return services.søknad.hentSøknad(søknadId)
                }

                override fun hentSøknadPdf(søknadId: UUID): Either<KunneIkkeLageSøknadPdf, PdfA> {
                    assertHarTilgangTilSøknad(søknadId)

                    return services.søknad.hentSøknadPdf(søknadId)
                }

                override fun opprettManglendeJournalpostOgOppgaveOgSøknadsbehandling(): OpprettManglendeJournalpostOgOppgaveOgSøknadsbehandlingResultat {
                    // Dette er et driftsendepunkt og vi vil ikke returnere kode 6/7/person-sensitive data.

                    return services.søknad.opprettManglendeJournalpostOgOppgaveOgSøknadsbehandling()
                }
            },
            brev = object : BrevService {

                override fun lagDokumentPdf(
                    command: GenererDokumentCommand,
                    id: UUID,
                ): Either<KunneIkkeLageDokument, Dokument.UtenMetadata> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun lagDokumentMedForsideSomVedlegg(
                    command: GenererDokumentCommand,
                    id: UUID,
                ): Either<KunneIkkeLageDokument, Dokument.UtenMetadata> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun leggTilForsideSomVedlegg(
                    pdf: PdfA,
                    brukerId: String,
                    sakstype: Sakstype,
                ): Either<KunneIkkeLageDokument, PdfA> {
                    kastKanKunKallesFraAnnenService()
                }

                override fun hentDokumentPdf(id: UUID): Either<FantIkkeDokument, DokumentPdf> {
                    return assertTilgangTilSakOgHentDokumentPdf(id)
                }

                override fun lagreDokument(
                    dokument: Dokument.MedMetadata,
                    transactionContext: TransactionContext?,
                ) = kastKanKunKallesFraAnnenService()

                override fun hentDokumenterFor(hentDokumenterForIdType: HentDokumenterForIdType): List<Dokument> {
                    when (hentDokumenterForIdType) {
                        is HentDokumenterForIdType.HentDokumenterForRevurdering -> assertHarTilgangTilRevurdering(
                            RevurderingId(hentDokumenterForIdType.id),
                        )

                        is HentDokumenterForIdType.HentDokumenterForHistoriskInfotrygdRevurdering -> {
                            val revurdering = checkNotNull(
                                services.historiskInfotrygdRevurderingService.hent(
                                    HistoriskInfotrygdRevurderingId(hentDokumenterForIdType.id),
                                ),
                            ) { "Fant ikke historisk revurdering ved tilgangskontroll for dokumenter" }
                            assertHarTilgangTilSak(revurdering.sakId)
                        }

                        is HentDokumenterForIdType.HentDokumenterForSak -> assertHarTilgangTilSak(
                            hentDokumenterForIdType.id,
                        )

                        is HentDokumenterForIdType.HentDokumenterForSøknad -> assertHarTilgangTilSøknad(
                            hentDokumenterForIdType.id,
                        )

                        is HentDokumenterForIdType.HentDokumenterForVedtak -> assertHarTilgangTilVedtak(
                            hentDokumenterForIdType.id,
                        )

                        is HentDokumenterForIdType.HentDokumenterForKlage -> assertHarTilgangTilKlage(
                            KlageId(hentDokumenterForIdType.id),
                        )
                    }.let {
                        return services.brev.hentDokumenterFor(hentDokumenterForIdType)
                    }
                }
            },
            fritekstService = object : FritekstService {
                override fun hentFritekst(hentDomain: FritekstHentDomain): Either<FritekstFeil, Fritekst> {
                    harTilgang(referanseId = hentDomain.referanseId, type = hentDomain.type, sakId = hentDomain.sakId)
                    return services.fritekstService.hentFritekst(hentDomain = hentDomain)
                }

                override fun hentFritekst(
                    referanseId: UUID,
                    type: FritekstType,
                    sessionContext: SessionContext?,
                ): Either<FritekstFeil, Fritekst> {
                    throw IllegalArgumentException("Denne metoden skal ikke benyttes til tilgangssjekk")
                }

                override fun lagreFritekst(fritekst: FritekstDomain) {
                    harTilgang(referanseId = fritekst.referanseId, type = fritekst.type, sakId = fritekst.sakId)
                    return services.fritekstService.lagreFritekst(fritekst)
                }

                override fun slettFritekst(
                    referanseId: UUID,
                    type: FritekstType,
                    sakId: UUID,
                ): Either<FritekstFeil, Unit> {
                    harTilgang(referanseId = referanseId, type = type, sakId = sakId)
                    return services.fritekstService.slettFritekst(referanseId = referanseId, type = type, sakId = sakId)
                }

                private fun harTilgang(referanseId: UUID, type: FritekstType, sakId: UUID) {
                    when (type) {
                        FritekstType.FRITEKST_BREV -> assertHarTilgangTilSak(referanseId)

                        FritekstType.FORHÅNDSVARSEL_SØKNADSBEHANDLING,
                        FritekstType.VEDTAKSBREV_SØKNADSBEHANDLING,
                        -> assertHarTilgangTilSøknadsbehandling(SøknadsbehandlingId(referanseId))

                        FritekstType.FORHÅNDSVARSEL_REVURDERING,
                        FritekstType.VEDTAKSBREV_REVURDERING,
                        -> assertHarTilgangTilRevurdering(RevurderingId(referanseId))

                        FritekstType.FORHÅNDSVARSEL_TILBAKEKREVING,
                        FritekstType.VEDTAKSBREV_TILBAKEKREVING,
                        FritekstType.NOTAT_TILBAKEKREVING,
                        -> {
                            assertHarTilgangTilSak(sakId)
                            if (!tilbakekrevingsbehandlingRepo.tilhørerSak(sakId, TilbakekrevingsbehandlingId(referanseId))) {
                                throw FritekstreferanseIkkePåSak()
                            }
                        }
                    }
                }
            },
            lukkSøknad = object : LukkSøknadService {
                override fun lukkSøknad(command: LukkSøknadCommand): Triple<Søknad.Journalført.MedOppgave.Lukket, LukketSøknadsbehandling?, Fnr> {
                    assertHarTilgangTilSøknad(command.søknadId)

                    return services.lukkSøknad.lukkSøknad(command)
                }

                override fun lagBrevutkast(
                    command: LukkSøknadCommand,
                ): Pair<Fnr, PdfA> {
                    assertHarTilgangTilSøknad(command.søknadId)

                    return services.lukkSøknad.lagBrevutkast(command)
                }
            },
            oppgave = object : OppgaveService {
                override fun opprettOppgave(config: OppgaveConfig) = kastKanKunKallesFraAnnenService()
                override fun opprettOppgaveMedSystembruker(config: OppgaveConfig) = kastKanKunKallesFraAnnenService()
                override fun lukkOppgave(oppgaveId: OppgaveId, tilordnetRessurs: OppdaterOppgaveInfo.TilordnetRessurs) =
                    kastKanKunKallesFraAnnenService()

                override fun lukkOppgaveMedSystembruker(
                    oppgaveId: OppgaveId,
                    tilordnetRessurs: OppdaterOppgaveInfo.TilordnetRessurs,
                ) = kastKanKunKallesFraAnnenService()

                override fun oppdaterOppgave(
                    oppgaveId: OppgaveId,
                    oppdaterOppgaveInfo: OppdaterOppgaveInfo,
                ): Either<KunneIkkeOppdatereOppgave, OppgaveHttpKallResponse> = kastKanKunKallesFraAnnenService()

                override fun oppdaterOppgaveMedSystembruker(
                    oppgaveId: OppgaveId,
                    oppdaterOppgaveInfo: OppdaterOppgaveInfo,
                ): Either<KunneIkkeOppdatereOppgave, OppgaveHttpKallResponse> = kastKanKunKallesFraAnnenService()

                override fun hentOppgave(oppgaveId: OppgaveId) = kastKanKunKallesFraAnnenService()

                override fun hentOppgaveMedSystembruker(oppgaveId: OppgaveId) = kastKanKunKallesFraAnnenService()
            },
            person = object : PersonService {
                override fun hentPerson(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Person> {
                    assertHarTilgangTilPerson(fnr, sakstype)
                    return services.person.hentPerson(fnr, sakstype)
                }

                override fun hentPersonMedSkjermingOgKontaktinfo(
                    fnr: Fnr,
                    sakstype: Sakstype,
                ): Either<KunneIkkeHentePerson, PersonMedSkjermingOgKontaktinfo> {
                    assertHarTilgangTilPerson(fnr, sakstype)
                    return services.person.hentPersonMedSkjermingOgKontaktinfo(fnr, sakstype)
                }

                override fun hentPersonMedSystembruker(fnr: Fnr, sakstype: Sakstype) = kastKanKunKallesFraAnnenService()

                override fun hentAktørIdMedSystembruker(fnr: Fnr, sakstype: Sakstype) =
                    kastKanKunKallesFraAnnenService()

                override fun sjekkTilgangTilPerson(fnr: Fnr, sakstype: Sakstype): Either<KunneIkkeHentePerson, Unit> {
                    return services.person.sjekkTilgangTilPerson(fnr, sakstype)
                }

                override fun hentFnrForSak(sakId: UUID) = kastKanKunKallesFraAnnenService()
                override fun borPåAdresse(
                    fnr: Fnr,
                    sakstype: Sakstype,
                ): Either<KunneIkkeHenteBorPåAdresse, BorPåAdresse> {
                    assertHarTilgangTilPerson(fnr, sakstype)
                    return services.person.borPåAdresse(fnr, sakstype)
                }
            },
            søknadsbehandling = SøknadsbehandlingServices(
                iverksettSøknadsbehandlingService = object : IverksettSøknadsbehandlingService {

                    override fun iverksett(command: IverksettSøknadsbehandlingCommand): Either<KunneIkkeIverksetteSøknadsbehandling, Triple<Sak, IverksattSøknadsbehandling, Stønadsvedtak>> {
                        assertHarTilgangTilSøknadsbehandling(command.behandlingId)
                        return services.søknadsbehandling.iverksettSøknadsbehandlingService.iverksett(command)
                    }

                    override fun iverksett(iverksattSøknadsbehandlingResponse: IverksattSøknadsbehandlingResponse<*>, kode6Vurdering: Kode6Vurdering) {
                        kastKanKunKallesFraAnnenService()
                    }
                },
                søknadsbehandlingService = object : SøknadsbehandlingService {
                    val service = services.søknadsbehandling.søknadsbehandlingService
                    override fun startBehandling(
                        request: SøknadsbehandlingService.OppstartRequest,
                    ): Either<KunneIkkeStarteSøknadsbehandling, Pair<Sak, VilkårsvurdertSøknadsbehandling.Uavklart>> {
                        assertHarTilgangTilSøknad(request.søknadId)
                        return service.startBehandling(request)
                    }

                    override fun beregn(request: SøknadsbehandlingService.BeregnRequest): Either<SøknadsbehandlingService.KunneIkkeBeregne, BeregnetSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.beregn(request)
                    }

                    override fun simuler(request: SøknadsbehandlingService.SimulerRequest): Either<KunneIkkeSimulereBehandling, SimulertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.simuler(request)
                    }

                    override fun sendTilAttestering(request: SøknadsbehandlingService.SendTilAttesteringRequest): Either<KunneIkkeSendeSøknadsbehandlingTilAttestering, SøknadsbehandlingTilAttestering> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.sendTilAttestering(request)
                    }

                    override fun leggTilBrevvalg(request: LeggTilBrevvalgRequest): Either<KunneIkkeLeggeTilVedtaksbrevvalgSøknad, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingsId as SøknadsbehandlingId)
                        return service.leggTilBrevvalg(request)
                    }

                    override fun underkjenn(request: SøknadsbehandlingService.UnderkjennRequest): Either<KunneIkkeUnderkjenneSøknadsbehandling, UnderkjentSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.underkjenn(request)
                    }

                    override fun returner(request: SøknadsbehandlingService.ReturnerBehandlingRequest): Either<KunneIkkeReturnereSøknadsbehandling, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.returner(request)
                    }

                    override fun genererBrevutkast(
                        command: BrevutkastForSøknadsbehandlingCommand,
                    ): Either<KunneIkkeGenerereBrevutkastForSøknadsbehandling, Pair<PdfA, Fnr>> {
                        assertHarTilgangTilSøknadsbehandling(command.søknadsbehandlingId)
                        return service.genererBrevutkast(command)
                    }

                    override fun hent(request: SøknadsbehandlingService.HentRequest): Either<SøknadsbehandlingService.FantIkkeBehandling, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.hent(request)
                    }

                    override fun oppdaterStønadsperiode(request: SøknadsbehandlingService.OppdaterStønadsperiodeRequest): Either<Sak.KunneIkkeOppdatereStønadsperiode, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.oppdaterStønadsperiode(request)
                    }

                    override fun leggTilUførevilkår(
                        request: LeggTilUførevurderingerRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<SøknadsbehandlingService.KunneIkkeLeggeTilUføreVilkår, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilUførevilkår(request, saksbehandler)
                    }

                    override fun leggTilLovligOpphold(
                        request: LeggTilLovligOppholdRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggetilLovligOppholdVilkårForSøknadsbehandling, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilLovligOpphold(request, saksbehandler)
                    }

                    override fun leggTilFamiliegjenforeningvilkår(
                        request: LeggTilFamiliegjenforeningRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<SøknadsbehandlingService.KunneIkkeLeggeTilFamiliegjenforeningVilkårService, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilFamiliegjenforeningvilkår(request, saksbehandler)
                    }

                    override fun leggTilFradragsgrunnlag(
                        request: LeggTilFradragsgrunnlagRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<SøknadsbehandlingService.KunneIkkeLeggeTilFradragsgrunnlag, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilFradragsgrunnlag(request, saksbehandler)
                    }

                    override fun leggTilFormuevilkår(
                        request: LeggTilFormuevilkårRequest,
                    ): Either<KunneIkkeLeggeTilVilkår.KunneIkkeLeggeTilFormuevilkår, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilFormuevilkår(request)
                    }

                    override fun hentForSøknad(søknadId: UUID) = kastKanKunKallesFraAnnenService()

                    override fun persisterSøknadsbehandling(
                        lukketSøknadbehandling: LukketSøknadsbehandling,
                        tx: TransactionContext,
                    ) = kastKanKunKallesFraAnnenService()

                    override fun leggTilUtenlandsopphold(
                        request: LeggTilFlereUtenlandsoppholdRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<SøknadsbehandlingService.KunneIkkeLeggeTilUtenlandsopphold, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilUtenlandsopphold(request, saksbehandler)
                    }

                    override fun leggTilOpplysningspliktVilkår(request: LeggTilOpplysningspliktRequest.Søknadsbehandling): Either<KunneIkkeLeggeTilOpplysningsplikt, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId)
                        return service.leggTilOpplysningspliktVilkår(request)
                    }

                    override fun leggTilPensjonsVilkår(
                        request: LeggTilPensjonsVilkårRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeTilPensjonsVilkår, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilPensjonsVilkår(request, saksbehandler)
                    }

                    override fun leggTilFlyktningVilkår(
                        request: LeggTilFlyktningVilkårRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeTilFlyktningVilkår, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilFlyktningVilkår(request, saksbehandler)
                    }

                    override fun leggTilFastOppholdINorgeVilkår(
                        request: LeggTilFastOppholdINorgeRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeFastOppholdINorgeVilkår, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilFastOppholdINorgeVilkår(request, saksbehandler)
                    }

                    override fun leggTilPersonligOppmøteVilkår(
                        request: LeggTilPersonligOppmøteVilkårRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeTilPersonligOppmøteVilkårForSøknadsbehandling, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilPersonligOppmøteVilkår(request, saksbehandler)
                    }

                    override fun leggTilInstitusjonsoppholdVilkår(
                        request: LeggTilInstitusjonsoppholdVilkårRequest,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeTilInstitusjonsoppholdVilkår, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilInstitusjonsoppholdVilkår(request, saksbehandler)
                    }

                    override fun leggTilBosituasjongrunnlag(
                        request: LeggTilBosituasjonerCommand,
                        saksbehandler: NavIdentBruker.Saksbehandler,
                    ): Either<KunneIkkeLeggeTilBosituasjongrunnlag, VilkårsvurdertSøknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(request.behandlingId as SøknadsbehandlingId)
                        return service.leggTilBosituasjongrunnlag(request, saksbehandler)
                    }

                    override fun oppdaterSkattegrunnlag(
                        søknadsbehandlingSkatt: SøknadsbehandlingSkatt,
                    ): Either<KunneIkkeLeggeTilSkattegrunnlag, Søknadsbehandling> {
                        assertHarTilgangTilSøknadsbehandling(søknadsbehandlingSkatt.behandlingId)
                        return service.oppdaterSkattegrunnlag(søknadsbehandlingSkatt)
                    }

                    override fun lagre(søknadsbehandling: Søknadsbehandling, sessionContext: TransactionContext) =
                        kastKanKunKallesFraAnnenService()

                    override fun hentSisteInnvilgetSøknadsbehandlingGrunnlagForSakFiltrerVekkSøknadsbehandling(
                        sakId: UUID,
                        søknadsbehandlingId: SøknadsbehandlingId,
                    ): Either<FeilVedHentingAvGjeldendeVedtaksdataForPeriode, Pair<Periode, GrunnlagsdataOgVilkårsvurderinger>> {
                        assertHarTilgangTilSak(sakId)
                        return service.hentSisteInnvilgetSøknadsbehandlingGrunnlagForSakFiltrerVekkSøknadsbehandling(
                            sakId,
                            søknadsbehandlingId,
                        )
                    }
                },
            ),
            ferdigstillVedtak = object : FerdigstillVedtakService {
                override fun ferdigstillVedtakEtterUtbetaling(
                    utbetaling: Utbetaling.OversendtUtbetaling.MedKvittering,
                    transactionContext: TransactionContext?,
                ) = kastKanKunKallesFraAnnenService()

                override fun ferdigstillVedtak(vedtakId: UUID): Either<KunneIkkeFerdigstilleVedtak, VedtakSomKanRevurderes> {
                    assertHarTilgangTilVedtak(vedtakId)
                    return services.ferdigstillVedtak.ferdigstillVedtak(vedtakId)
                }

                override fun lukkOppgaveMedBruker(
                    behandling: Stønadsbehandling,
                    tilordnetRessurs: OppdaterOppgaveInfo.TilordnetRessurs,
                ) = kastKanKunKallesFraAnnenService()
            },
            revurdering = object : RevurderingService {
                override fun hentRevurdering(revurderingId: RevurderingId): AbstraktRevurdering? {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.hentRevurdering(revurderingId)
                }

                override fun opprettRevurdering(
                    command: OpprettRevurderingCommand,
                ): Either<KunneIkkeOppretteRevurdering, OpprettetRevurdering> {
                    assertHarTilgangTilSak(command.sakId)
                    return services.revurdering.opprettRevurdering(command)
                }

                override fun oppdaterRevurdering(
                    command: OppdaterRevurderingCommand,
                ): Either<KunneIkkeOppdatereRevurdering, OpprettetRevurdering> {
                    assertHarTilgangTilRevurdering(command.revurderingId)
                    return services.revurdering.oppdaterRevurdering(command)
                }

                override fun returnerRevurdering(request: RevurderingService.ReturnerRevurderingRequest): Either<KunneIkkeReturnereRevurdering, Revurdering> {
                    assertHarTilgangTilRevurdering(request.revurderingId)
                    return services.revurdering.returnerRevurdering(request)
                }

                override fun beregnOgSimuler(
                    revurderingId: RevurderingId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeBeregneOgSimulereRevurdering, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.beregnOgSimuler(
                        revurderingId = revurderingId,
                        saksbehandler = saksbehandler,
                    )
                }

                override fun lagreOgSendForhåndsvarsel(
                    revurderingId: RevurderingId,
                    utførtAv: NavIdentBruker.Saksbehandler,
                    fritekst: String?,
                ): Either<KunneIkkeForhåndsvarsle, Revurdering> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.lagreOgSendForhåndsvarsel(
                        revurderingId,
                        utførtAv,
                        fritekst,
                    )
                }

                override fun lagBrevutkastForForhåndsvarsling(
                    revurderingId: RevurderingId,
                    utførtAv: NavIdentBruker.Saksbehandler,
                    fritekst: String,
                ): Either<KunneIkkeLageBrevutkastForRevurdering, PdfA> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.lagBrevutkastForForhåndsvarsling(revurderingId, utførtAv, fritekst)
                }

                override fun sendTilAttestering(
                    request: SendTilAttesteringRequest,
                ): Either<KunneIkkeSendeRevurderingTilAttestering, Revurdering> {
                    assertHarTilgangTilRevurdering(request.revurderingId)
                    return services.revurdering.sendTilAttestering(request)
                }

                override fun leggTilBrevvalg(request: LeggTilBrevvalgRequest): Either<KunneIkkeLeggeTilVedtaksbrevvalg, Revurdering> {
                    assertHarTilgangTilRevurdering(request.behandlingsId as RevurderingId)
                    return services.revurdering.leggTilBrevvalg(request)
                }

                override fun lagBrevutkastForRevurdering(
                    revurderingId: RevurderingId,
                ): Either<KunneIkkeLageBrevutkastForRevurdering, PdfA> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.lagBrevutkastForRevurdering(revurderingId)
                }

                override fun iverksett(
                    revurderingId: RevurderingId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeIverksetteRevurdering, IverksattRevurdering> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.iverksett(revurderingId, attestant)
                }

                override fun underkjenn(
                    revurderingId: RevurderingId,
                    attestering: Attestering.Underkjent,
                ): Either<KunneIkkeUnderkjenneRevurdering, UnderkjentRevurdering> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.underkjenn(revurderingId, attestering)
                }

                override fun leggTilUførevilkår(
                    request: LeggTilUførevurderingerRequest,
                ): Either<KunneIkkeLeggeTilUføreVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilUførevilkår(request)
                }

                override fun leggTilUtenlandsopphold(
                    request: LeggTilFlereUtenlandsoppholdRequest,
                ): Either<KunneIkkeLeggeTilUtenlandsopphold, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilUtenlandsopphold(request)
                }

                override fun leggTilFradragsgrunnlag(request: LeggTilFradragsgrunnlagRequest): Either<KunneIkkeLeggeTilFradragsgrunnlag, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilFradragsgrunnlag(request)
                }

                override fun leggTilBosituasjongrunnlag(request: LeggTilBosituasjonerForRevurderingCommand): Either<KunneIkkeLeggeTilBosituasjongrunnlagForRevurdering, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilBosituasjongrunnlag(request)
                }

                override fun leggTilFormuegrunnlag(request: LeggTilFormuevilkårRequest): Either<KunneIkkeLeggeTilFormuegrunnlag, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilFormuegrunnlag(request)
                }

                override fun avsluttRevurdering(
                    revurderingId: RevurderingId,
                    begrunnelse: String,
                    brevvalg: Brevvalg.SaksbehandlersValg?,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeAvslutteRevurdering, AbstraktRevurdering> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.avsluttRevurdering(
                        revurderingId,
                        begrunnelse,
                        brevvalg,
                        saksbehandler,
                    )
                }

                override fun leggTilOpplysningspliktVilkår(request: LeggTilOpplysningspliktRequest.Revurdering): Either<KunneIkkeLeggeTilOpplysningsplikt, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId)
                    return services.revurdering.leggTilOpplysningspliktVilkår(request)
                }

                override fun leggTilPensjonsVilkår(request: LeggTilPensjonsVilkårRequest): Either<KunneIkkeLeggeTilPensjonsVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilPensjonsVilkår(request)
                }

                override fun leggTilFamiliegjenforeningvilkår(request: LeggTilFamiliegjenforeningRequest): Either<Revurdering.KunneIkkeLeggeTilFamiliegjenforeningVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilFamiliegjenforeningvilkår(request)
                }

                override fun leggTilLovligOppholdVilkår(
                    request: LeggTilLovligOppholdRequest,
                ) = assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId).let {
                    services.revurdering.leggTilLovligOppholdVilkår(request)
                }

                override fun leggTilFlyktningVilkår(request: LeggTilFlyktningVilkårRequest): Either<KunneIkkeLeggeTilFlyktningVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilFlyktningVilkår(request)
                }

                override fun leggTilFastOppholdINorgeVilkår(request: LeggTilFastOppholdINorgeRequest): Either<KunneIkkeLeggeFastOppholdINorgeVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilFastOppholdINorgeVilkår(request)
                }

                override fun leggTilPersonligOppmøteVilkår(request: LeggTilPersonligOppmøteVilkårRequest): Either<KunneIkkeLeggeTilPersonligOppmøteVilkårForRevurdering, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilPersonligOppmøteVilkår(request)
                }

                override fun leggTilInstitusjonsoppholdVilkår(request: LeggTilInstitusjonsoppholdVilkårRequest): Either<KunneIkkeLeggeTilInstitusjonsoppholdVilkår, RevurderingOgFeilmeldingerResponse> {
                    assertHarTilgangTilRevurdering(request.behandlingId as RevurderingId)
                    return services.revurdering.leggTilInstitusjonsoppholdVilkår(request)
                }

                override fun defaultTransactionContext(): TransactionContext {
                    return services.revurdering.defaultTransactionContext()
                }

                override fun lagBrevutkastForAvslutting(
                    revurderingId: RevurderingId,
                    fritekst: String,
                    avsluttetAv: NavIdentBruker,
                ): Either<KunneIkkeLageBrevutkastForAvsluttingAvRevurdering, Pair<Fnr, PdfA>> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.revurdering.lagBrevutkastForAvslutting(revurderingId, fritekst, avsluttetAv)
                }
            },
            stansYtelse = object : StansYtelseService {

                override fun vurderKode6ForAutomatiskStans(
                    sak: Sak,
                    fraOgMed: FørsteDagIMåneden,
                ): Kode6Vurdering {
                    kastKanKunKallesFraAnnenService()
                }

                override fun stansAvYtelse(request: StansYtelseRequest): Either<KunneIkkeStanseYtelse, StansAvYtelseRevurdering.SimulertStansAvYtelse> {
                    assertHarTilgangTilSak(request.sakId)
                    return services.stansYtelse.stansAvYtelse(request)
                }

                override fun stansAvYtelseITransaksjon(
                    request: StansYtelseRequest,
                    transactionContext: TransactionContext,
                    kode6Vurdering: Kode6Vurdering,
                ): StansAvYtelseRevurdering.SimulertStansAvYtelse {
                    kastKanKunKallesFraAnnenService()
                }

                override fun iverksettStansAvYtelse(
                    revurderingId: RevurderingId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeIverksetteStansYtelse, StansAvYtelseRevurdering.IverksattStansAvYtelse> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.stansYtelse.iverksettStansAvYtelse(
                        revurderingId = revurderingId,
                        attestant = attestant,
                    )
                }

                override fun iverksettStansAvYtelseITransaksjon(
                    revurderingId: RevurderingId,
                    attestant: NavIdentBruker.Attestant,
                    transactionContext: TransactionContext,
                    kode6Vurdering: Kode6Vurdering,
                ): IverksettStansAvYtelseITransaksjonResponse {
                    kastKanKunKallesFraAnnenService()
                }
            },
            gjenopptaYtelse = object : GjenopptaYtelseService {
                override fun gjenopptaYtelse(
                    request: GjenopptaYtelseRequest,
                ): Either<KunneIkkeSimulereGjenopptakAvYtelse, Pair<GjenopptaYtelseRevurdering.SimulertGjenopptakAvYtelse, ForskjellerMellomUtbetalingOgSimulering?>> {
                    assertHarTilgangTilSak(request.sakId)
                    return services.gjenopptaYtelse.gjenopptaYtelse(request)
                }

                override fun iverksettGjenopptakAvYtelse(
                    revurderingId: RevurderingId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeIverksetteGjenopptakAvYtelseForRevurdering, GjenopptaYtelseRevurdering.IverksattGjenopptakAvYtelse> {
                    assertHarTilgangTilRevurdering(revurderingId)
                    return services.gjenopptaYtelse.iverksettGjenopptakAvYtelse(revurderingId, attestant)
                }
            },
            vedtakService = object : VedtakService {
                override fun lagre(vedtak: Vedtak) = kastKanKunKallesFraAnnenService()

                override fun lagreITransaksjon(
                    vedtak: Vedtak,
                    tx: TransactionContext,
                ) = kastKanKunKallesFraAnnenService()

                override fun hentForVedtakId(vedtakId: UUID) = kastKanKunKallesFraAnnenService()

                override fun hentForRevurderingId(revurderingId: RevurderingId) = kastKanKunKallesFraAnnenService()

                override fun hentJournalpostId(vedtakId: UUID) = kastKanKunKallesFraAnnenService()

                override fun hentInnvilgetFnrForMåned(måned: Måned): InnvilgetForMåned {
                    return services.vedtakService.hentInnvilgetFnrForMåned(måned)
                }

                override fun hentAlleSakerMedInnvilgetVedtak(): SakerMedVedtakForFrikort {
                    return services.vedtakService.hentAlleSakerMedInnvilgetVedtak()
                }

                override fun hentInnvilgetFnrFraOgMedMåned(måned: Måned, inkluderEps: Boolean): List<Fnr> {
                    return services.vedtakService.hentInnvilgetFnrFraOgMedMåned(måned, inkluderEps)
                }

                override fun hentForUtbetaling(utbetalingId: UUID30, sessionContext: SessionContext?) =
                    kastKanKunKallesFraAnnenService()

                override fun hentForBrukerFødselsnumreOgFraOgMedMåned(
                    fødselsnumre: List<Fnr>,
                    fraOgMed: Måned,
                ) = kastKanKunKallesFraAnnenService()

                override fun hentForEpsFødselsnumreOgFraOgMedMåned(
                    fnr: List<Fnr>,
                    fraOgMedEllerSenere: Måned,
                ) = kastKanKunKallesFraAnnenService()

                override fun hentSøknadsbehandlingsvedtakFraOgMed(fraOgMed: LocalDate): List<UUID> =
                    kastKanKunKallesFraAnnenService()

                override fun hentForReguleringId(reguleringId: ReguleringId) = kastKanKunKallesFraAnnenService()

                override fun startNySøknadsbehandlingForAvslag(
                    sakId: UUID,
                    vedtakId: UUID,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    cmd: NySøknadCommandOmgjøring,
                ): Either<KunneIkkeStarteNySøknadsbehandling, Søknadsbehandling> {
                    assertHarTilgangTilVedtak(vedtakId)
                    return services.vedtakService.startNySøknadsbehandlingForAvslag(sakId, vedtakId, saksbehandler, cmd)
                }
            },
            nøkkeltallService = object : NøkkeltallService {
                override fun hentNøkkeltallSakstyper(): List<NøkkeltallPerSakstype> {
                    return services.nøkkeltallService.hentNøkkeltallSakstyper()
                }
            },
            avslåSøknadManglendeDokumentasjonService = object : AvslåSøknadManglendeDokumentasjonService {
                override fun avslå(command: AvslagSøknadCmd): Either<KunneIkkeAvslåSøknad, Sak> {
                    assertHarTilgangTilSøknad(command.søknadId)
                    return services.avslåSøknadManglendeDokumentasjonService.avslå(command)
                }

                override fun genererBrevForhåndsvisning(command: AvslagSøknadCmd): Either<KunneIkkeLageDokument, Pair<Fnr, PdfA>> {
                    assertHarTilgangTilSøknad(command.søknadId)
                    return services.avslåSøknadManglendeDokumentasjonService.genererBrevForhåndsvisning(command)
                }
            },
            klageService = object : KlageService {
                override fun opprett(request: NyKlageRequest): Either<KunneIkkeOppretteKlage, OpprettetKlage> {
                    assertHarTilgangTilSak(request.sakId)
                    return services.klageService.opprett(request)
                }

                override fun hentKlage(klageId: KlageId): Klage? {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.hentKlage(klageId)
                }

                override fun vilkårsvurder(command: VurderKlagevilkårCommand): Either<KunneIkkeVilkårsvurdereKlage, VilkårsvurdertKlage> {
                    assertHarTilgangTilKlage(command.klageId)
                    return services.klageService.vilkårsvurder(command)
                }

                override fun bekreftVilkårsvurderinger(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeBekrefteKlagesteg, VilkårsvurdertKlage.Bekreftet> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.bekreftVilkårsvurderinger(klageId, saksbehandler)
                }

                override fun vurder(request: KlageVurderingerRequest): Either<KunneIkkeVurdereKlage, VurdertKlage> {
                    assertHarTilgangTilKlage(request.klageId)
                    return services.klageService.vurder(request)
                }

                override fun bekreftVurderinger(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeBekrefteKlagesteg, VurdertKlage.Bekreftet> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.bekreftVurderinger(klageId, saksbehandler)
                }

                override fun leggTilAvvistFritekstTilBrev(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    fritekst: String,
                ): Either<KunneIkkeLeggeTilFritekstForAvvist, AvvistKlage> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.leggTilAvvistFritekstTilBrev(klageId, saksbehandler, fritekst)
                }

                override fun oppdaterFritekstTilBrev(
                    sakId: UUID,
                    klageId: KlageId,
                    attestant: NavIdentBruker.Attestant,
                    fritekst: String,
                ): Either<KunneIkkeOppdatereKlagebrev, KlageTilAttestering> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.oppdaterFritekstTilBrev(
                        sakId = sakId,
                        klageId = klageId,
                        attestant = attestant,
                        fritekst = fritekst,
                    )
                }

                override fun sendTilAttestering(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeSendeKlageTilAttestering, KlageTilAttestering> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.sendTilAttestering(klageId, saksbehandler)
                }

                override fun ferdigstillOmgjøring(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeFerdigstilleOmgjøringsKlage, FerdigstiltOmgjortKlage> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.ferdigstillOmgjøring(klageId, saksbehandler)
                }

                override fun underkjenn(request: UnderkjennKlageRequest): Either<KunneIkkeUnderkjenneKlage, Klage> {
                    assertHarTilgangTilKlage(request.klageId)
                    return services.klageService.underkjenn(request)
                }

                override fun oversend(
                    sakId: UUID,
                    klageId: KlageId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeOversendeKlage, OversendtKlage> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.oversend(sakId, klageId, attestant)
                }

                override fun iverksettAvvistKlage(
                    klageId: KlageId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeIverksetteAvvistKlage, IverksattAvvistKlage> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.iverksettAvvistKlage(klageId, attestant)
                }

                override fun brevutkast(
                    sakId: UUID,
                    klageId: KlageId,
                    ident: NavIdentBruker,
                ): Either<KunneIkkeLageBrevutkast, PdfA> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.brevutkast(sakId, klageId, ident)
                }

                override fun avslutt(
                    klageId: KlageId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    begrunnelse: String,
                ): Either<KunneIkkeAvslutteKlage, AvsluttetKlage> {
                    assertHarTilgangTilKlage(klageId)
                    return services.klageService.avslutt(
                        klageId = klageId,
                        saksbehandler = saksbehandler,
                        begrunnelse = begrunnelse,
                    )
                }
            },
            klageinstanshendelseService = object : KlageinstanshendelseService {
                override fun lagre(hendelse: UprosessertKlageinstanshendelse) = kastKanKunKallesFraAnnenService()
                override fun håndterUtfallFraKlageinstans(
                    deserializeAndMap: (id: UUID, opprettet: Tidspunkt, json: String) -> Either<KunneIkkeTolkeKlageinstanshendelse, TolketKlageinstanshendelse>,
                ) = kastKanKunKallesFraAnnenService()
            },
            journalpostAdresseService = object : JournalpostAdresseService {
                override suspend fun hentKlageDokumenterMedAdresseForSak(
                    sakId: UUID,
                ) = services.journalpostAdresseService.also {
                    assertHarTilgangTilSak(sakId)
                }.hentKlageDokumenterMedAdresseForSak(sakId)

                override suspend fun hentAdresseForDokumentIdForInterneDokumenter(
                    dokumentId: UUID,
                    journalpostId: JournalpostId,
                ) = assertTilgangTilSakOgHentDokumentPdf(dokumentId).fold(
                    ifLeft = { AdresseServiceFeil.FantIkkeDokument.left() },
                    ifRight = {
                        services.journalpostAdresseService.hentAdresseForDokumentIdForInterneDokumenter(
                            dokumentId = dokumentId,
                            journalpostId = journalpostId,
                        )
                    },
                )
            },
            reguleringManuellService = object : ReguleringManuellService {
                override fun avslutt(
                    reguleringId: ReguleringId,
                    avsluttetAv: NavIdentBruker.Saksbehandler,
                    begrunnelse: String,
                ): Either<KunneIkkeAvslutte, AvsluttetRegulering> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.avslutt(
                        reguleringId,
                        avsluttetAv,
                        begrunnelse = begrunnelse,
                    )
                }

                override fun hentStatusForÅpneManuelleReguleringer(): List<ReguleringSomKreverManuellBehandling> {
                    return services.reguleringManuellService.hentStatusForÅpneManuelleReguleringer()
                }

                override fun opprettManuellRegulering(
                    sakId: UUID,
                    begrunnelse: String,
                    reguleringsvariant: Reguleringsvariant,
                    fraOgMed: Måned?,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeOppretteManuellRegulering, ManuellReguleringVisning> {
                    assertHarTilgangTilSak(sakId)
                    return services.reguleringManuellService.opprettManuellRegulering(
                        sakId,
                        begrunnelse,
                        reguleringsvariant,
                        fraOgMed,
                        saksbehandler,
                    )
                }

                override fun hentRegulering(
                    reguleringId: ReguleringId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeHenteReguleringsgrunnlag, ManuellReguleringVisning> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.hentRegulering(
                        reguleringId,
                        saksbehandler,
                    )
                }

                override fun beregnReguleringManuelt(
                    reguleringId: ReguleringId,
                    uføregrunnlag: List<Uføregrunnlag>,
                    fradrag: List<Fradragsgrunnlag>,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.BeregnetRegulering> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.beregnReguleringManuelt(
                        reguleringId,
                        uføregrunnlag,
                        fradrag,
                        saksbehandler,
                    )
                }

                override fun forhåndsvisVedtaksbrev(
                    reguleringId: ReguleringId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeRegulereManuelt, PdfA> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.forhåndsvisVedtaksbrev(reguleringId, attestant)
                }

                override fun reguleringTilAttestering(
                    reguleringId: ReguleringId,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.TilAttestering> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.reguleringTilAttestering(reguleringId, saksbehandler)
                }

                override fun godkjennRegulering(
                    reguleringId: ReguleringId,
                    attestant: NavIdentBruker.Attestant,
                ): Either<KunneIkkeRegulereManuelt, IverksattRegulering> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.godkjennRegulering(reguleringId, attestant)
                }

                override fun underkjennRegulering(
                    reguleringId: ReguleringId,
                    attestant: NavIdentBruker.Attestant,
                    kommentar: String,
                ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.BeregnetRegulering> {
                    assertHarTilgangTilRegulering(reguleringId)
                    return services.reguleringManuellService.underkjennRegulering(reguleringId, attestant, kommentar)
                }
            },
            reguleringGrunnbeløpAutomatiskService = object : ReguleringGrunnbeløpAutomatiskService {
                override fun startAutomatiskRegulering(
                    fraOgMedMåned: Måned,
                    grunnbeløpRegulering: Boolean,
                ): List<Either<BleIkkeRegulert, ReguleringOppsummering>> {
                    return services.reguleringGrunnbeløpAutomatiskService.startAutomatiskRegulering(
                        fraOgMedMåned,
                        grunnbeløpRegulering,
                    )
                }

                override fun startAutomatiskReguleringForInnsyn(
                    command: StartAutomatiskReguleringForInnsynCommand,
                ) {
                    return services.reguleringGrunnbeløpAutomatiskService.startAutomatiskReguleringForInnsyn(command)
                }
            },
            sendPåminnelserOmNyStønadsperiodeService = object : SendPåminnelserOmNyStønadsperiodeService {
                override fun sendPåminnelser(): SendPåminnelseNyStønadsperiodeContext {
                    kastKanKunKallesFraAnnenService()
                }
            },
            skatteService = object : SkatteService {
                override fun hentSamletSkattegrunnlag(
                    fnr: Fnr,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                ): Skattegrunnlag {
                    // TODO(SEBSOB): Ta inn sakstype eksplisitt her i stedet for å utlede den via firstOrNull().
                    val sak = services.sak.hentSakInfoPåFnr(fnr).firstOrNull() ?: throw Tilgangssjekkfeil(
                        KunneIkkeHentePerson.Ukjent,
                        fnr,
                    )
                    assertHarTilgangTilPerson(fnr, sak.type)
                    return services.skatteService.hentSamletSkattegrunnlag(fnr, saksbehandler)
                }

                override fun hentSamletSkattegrunnlagForÅr(
                    fnr: Fnr,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    yearRange: YearRange,
                ): Skattegrunnlag {
                    // TODO(SEBSOB): Ta inn sakstype eksplisitt her i stedet for å utlede den via firstOrNull().
                    val sak = services.sak.hentSakInfoPåFnr(fnr).firstOrNull() ?: throw Tilgangssjekkfeil(
                        KunneIkkeHentePerson.Ukjent,
                        fnr,
                    )
                    assertHarTilgangTilPerson(fnr, sak.type)
                    return services.skatteService.hentSamletSkattegrunnlagForÅr(fnr, saksbehandler, yearRange)
                }

                override fun hentOgLagSkattePdf(request: FrioppslagSkattRequest): Either<KunneIkkeHenteOgLagePdfAvSkattegrunnlag, PdfA> {
                    request.fnr?.let {
                        assertHarTilgangTilPerson(it, request.sakstype)
                    }
                    request.epsFnr?.let {
                        assertHarTilgangTilPerson(it, request.sakstype)
                    }
                    return services.skatteService.hentOgLagSkattePdf(request)
                }

                override fun hentLagOgJournalførSkattePdf(request: FrioppslagSkattRequest): Either<KunneIkkeGenerereSkattePdfOgJournalføre, PdfA> {
                    request.fnr?.let { assertHarTilgangTilPerson(it, request.sakstype) }
                    request.epsFnr?.let { assertHarTilgangTilPerson(it, request.sakstype) }
                    return services.skatteService.hentLagOgJournalførSkattePdf(request)
                }
            },
            kontrollsamtaleSetup = object : KontrollsamtaleSetup {
                override val kontrollsamtaleService: KontrollsamtaleService = object : KontrollsamtaleService {
                    val service = services.kontrollsamtaleSetup.kontrollsamtaleService
                    override fun hentNestePlanlagteKontrollsamtale(
                        sakId: UUID,
                        sessionContext: SessionContext?,
                    ): Either<KunneIkkeHenteKontrollsamtale, Kontrollsamtale> {
                        assertHarTilgangTilSak(sakId)
                        return service.hentNestePlanlagteKontrollsamtale(sakId, sessionContext)
                    }

                    override fun hentInnkalteKontrollsamtalerMedFristUtløptPåDato(fristPåDato: LocalDate) =
                        kastKanKunKallesFraAnnenService()

                    override fun lagre(kontrollsamtale: Kontrollsamtale, sessionContext: SessionContext?) =
                        kastKanKunKallesFraAnnenService()

                    override fun hentKontrollsamtaler(sakId: UUID): Kontrollsamtaler {
                        assertHarTilgangTilSak(sakId)
                        return service.hentKontrollsamtaler(sakId)
                    }

                    override fun annullerKontrollsamtale(
                        sakId: UUID,
                        kontrollsamtaleId: UUID,
                        utførtAv: NavIdentBruker.Saksbehandler,
                        sessionContext: SessionContext?,
                    ): Either<KunneIkkeAnnullereKontrollsamtale, Kontrollsamtale> {
                        assertHarTilgangTilSak(sakId)
                        return service.annullerKontrollsamtale(sakId, kontrollsamtaleId, utførtAv, sessionContext)
                    }

                    override fun opprettKontrollsamtale(
                        command: OpprettKontrollsamtaleCommand,
                        sessionContext: SessionContext?,
                    ): Either<KanIkkeOppretteKontrollsamtale, Kontrollsamtale> {
                        return service.opprettKontrollsamtale(command, sessionContext)
                    }

                    override fun oppdaterInnkallingsmånedPåKontrollsamtale(
                        command: OppdaterInnkallingsmånedPåKontrollsamtaleCommand,
                        sessionContext: SessionContext?,
                    ): Either<KunneIkkeOppdatereInnkallingsmånedPåKontrollsamtale, Kontrollsamtale> {
                        return service.oppdaterInnkallingsmånedPåKontrollsamtale(command, sessionContext)
                    }

                    override fun oppdaterStatusPåKontrollsamtale(
                        command: OppdaterStatusPåKontrollsamtaleCommand,
                        sessionContext: SessionContext?,
                    ): Either<KunneIkkeOppdatereStatusPåKontrollsamtale, Kontrollsamtale> {
                        return service.oppdaterStatusPåKontrollsamtale(command, sessionContext)
                    }

                    override fun hentKontrollsamtalerMedFristIPeriode(periode: Periode) =
                        kastKanKunKallesFraAnnenService()

                    override fun kallInnTilKontrollsamtale(
                        kontrollsamtale: Kontrollsamtale,
                    ) = kastKanKunKallesFraAnnenService()

                    override fun hentPlanlagteKontrollsamtaler(
                        sessionContext: SessionContext?,
                    ) = kastKanKunKallesFraAnnenService()

                    override fun hentFristUtløptFørEllerPåDato(fristFørEllerPåDato: LocalDate) =
                        kastKanKunKallesFraAnnenService()
                }

                override val annullerKontrollsamtaleService: AnnullerKontrollsamtaleVedOpphørService
                    get() = kastKanKunKallesFraAnnenService()

                override val opprettPlanlagtKontrollsamtaleService: OpprettKontrollsamtaleVedNyStønadsperiodeService
                    get() = kastKanKunKallesFraAnnenService()

                override val utløptFristForKontrollsamtaleService: UtløptFristForKontrollsamtaleService
                    get() = kastKanKunKallesFraAnnenService()
            },
            resendStatistikkhendelserService =
            object : ResendStatistikkhendelserService {
                override fun resendIverksattSøknadsbehandling(fraOgMedDato: LocalDate) {
                    // Driftsendepunkt, ingen direkteoppslag på person og ingen returdata
                    services.resendStatistikkhendelserService.resendIverksattSøknadsbehandling(fraOgMedDato)
                }

                override fun resendStatistikkForVedtak(
                    vedtakId: UUID,
                    requiredType: KClass<*>?,
                ): Either<Unit, Unit> {
                    // Driftsendepunkt - returnerer ikke data, bare status
                    return services.resendStatistikkhendelserService.resendStatistikkForVedtak(
                        vedtakId,
                        requiredType,
                    )
                }

                override fun resendStatistikkForSak(fraOgMed: LocalDate, tilOgMed: LocalDate) {
                    return services.resendStatistikkhendelserService.resendStatistikkForSak(fraOgMed, tilOgMed)
                }
            },
            personhendelseService = object : PersonhendelseService {
                override fun prosesserNyHendelse(fraOgMed: Måned, personhendelse: Personhendelse.IkkeTilknyttetSak) {
                    // Driftsendepunkt ingen returdata
                    services.personhendelseService.prosesserNyHendelse(fraOgMed, personhendelse)
                }

                override fun behandlePersonhendelserAutomatisk() {
                    // Jobb ingen returdata
                    services.personhendelseService.behandlePersonhendelserAutomatisk()
                }

                override fun opprettOppgaverForPersonhendelser() {
                    // Driftsendepunkt ingen returdata
                    services.personhendelseService.opprettOppgaverForPersonhendelser()
                }

                override fun dryRunPersonhendelser(
                    fraOgMed: Måned,
                    personhendelser: List<Personhendelse.IkkeTilknyttetSak>,
                ): DryrunResult {
                    // Driftsendepunkt - minimal returdata
                    return services.personhendelseService.dryRunPersonhendelser(fraOgMed, personhendelser)
                }
            },
            // TODO: RM det er jo en jobb aldri eksponert i en route
            stønadStatistikkJobService = object : StønadStatistikkJobService {
                override fun lagMånedligStønadstatistikk() {
                    services.stønadStatistikkJobService.lagMånedligStønadstatistikk()
                }

                override fun lagStatistikkForFlereMåneder(fraOgMed: YearMonth, tilOgMed: YearMonth) {
                    services.stønadStatistikkJobService.lagStatistikkForFlereMåneder(fraOgMed, tilOgMed)
                }

                override fun sendMånederTilBQ(fraOgMed: YearMonth, tilOgMed: YearMonth) {
                    services.stønadStatistikkJobService.sendMånederTilBQ(fraOgMed, tilOgMed)
                }
            },
            fradragsjobbenService = object : FradragsjobbenService {
                override fun sjekkLøpendeSakerForFradragIEksterneSystemer(
                    måned: Måned,
                    dryRun: Boolean,
                ): Either<FradragsSjekkFeil, Unit> {
                    return services.fradragsjobbenService.sjekkLøpendeSakerForFradragIEksterneSystemer(måned, dryRun)
                }

                override fun kjørFradragssjekkForMånedMedValidering(
                    måned: Måned,
                    dryRun: Boolean,
                ): Either<FradragsSjekkFeil, Unit> {
                    return services.fradragsjobbenService.kjørFradragssjekkForMånedMedValidering(måned, dryRun)
                }

                override fun validerKjøringForMåned(måned: Måned): FradragsSjekkFeil? {
                    return services.fradragsjobbenService.validerKjøringForMåned(måned)
                }

                override fun harOrdinaerKjoringForMåned(måned: Måned): Boolean {
                    return services.fradragsjobbenService.harOrdinaerKjoringForMåned(måned)
                }

                override fun hentSisteResultatForDrift() = services.fradragsjobbenService.hentSisteResultatForDrift()
            },
            sakstatistikkBigQueryService = object : SakStatistikkBigQueryService {
                override fun lastTilBigQuery(fraOgMed: LocalDate, tilOgMed: LocalDate) {
                    services.sakstatistikkBigQueryService.lastTilBigQuery(fraOgMed, tilOgMed)
                }

                override fun erstattSakStatistikk(sekvensIder: List<Long>) =
                    services.sakstatistikkBigQueryService.erstattSakStatistikk(sekvensIder)

                override fun forhåndsvisErstattSakStatistikk(sekvensIder: List<Long>) =
                    services.sakstatistikkBigQueryService.forhåndsvisErstattSakStatistikk(sekvensIder)
            },
            statistikkVisningService = object : StatistikkVisningService {
                override fun hentSakstatistikk(nøkkel: SakStatistikkVisningsvalg): SakstatistikkSvar {
                    return services.statistikkVisningService.hentSakstatistikk(nøkkel)
                }

                override fun genererSakstatistikk(aggregatIder: List<UUID>) {
                    services.statistikkVisningService.genererSakstatistikk(aggregatIder)
                }

                override fun genererVentendeSakstatistikk(maksAntall: Int) {
                    services.statistikkVisningService.genererVentendeSakstatistikk(maksAntall)
                }

                override fun hentStønadstatistikk(
                    fraOgMed: YearMonth,
                    tilOgMed: YearMonth,
                ): StønadstatistikkSvar {
                    return services.statistikkVisningService.hentStønadstatistikk(fraOgMed, tilOgMed)
                }

                override fun genererStønadstatistikk(aggregatIder: List<UUID>) {
                    services.statistikkVisningService.genererStønadstatistikk(aggregatIder)
                }

                override fun genererVentendeStønadstatistikk(maksAntall: Int) {
                    services.statistikkVisningService.genererVentendeStønadstatistikk(maksAntall)
                }
            },
            fritekstAvslagService = object : FritekstAvslagService {
                override fun hentOgSendAvslagFritekstTilBigquery() {
                    services.fritekstAvslagService.hentOgSendAvslagFritekstTilBigquery()
                }
            },
            søknadStatistikkService = object : SøknadStatistikkService {
                override fun hentogSendSøknadStatistikkTilBigquery() {
                    services.søknadStatistikkService.hentogSendSøknadStatistikkTilBigquery()
                }
            },
            mottakerService = object : MottakerService {
                override fun hentMottaker(
                    mottakerIdentifikator: MottakerIdentifikator,
                    sakId: UUID,
                    transactionContext: TransactionContext?,
                ): Either<FeilkoderMottaker, MottakerDomain?> {
                    assertHarTilgangTilSak(sakId)
                    return services.mottakerService.hentMottaker(mottakerIdentifikator, sakId)
                }

                override fun lagreMottaker(
                    mottaker: LagreMottaker,
                    sakId: UUID,
                ): Either<FeilkoderMottaker, MottakerDomain> {
                    assertHarTilgangTilSak(sakId)
                    return services.mottakerService.lagreMottaker(mottaker, sakId)
                }

                override fun oppdaterMottaker(
                    mottaker: OppdaterMottaker,
                    sakId: UUID,
                ): Either<FeilkoderMottaker, Unit> {
                    assertHarTilgangTilSak(sakId)
                    return services.mottakerService.oppdaterMottaker(mottaker, sakId)
                }

                override fun slettMottaker(
                    mottakerIdentifikator: MottakerIdentifikator,
                    sakId: UUID,
                ): Either<FeilkoderMottaker, Unit> {
                    assertHarTilgangTilSak(sakId)
                    return services.mottakerService.slettMottaker(mottakerIdentifikator, sakId)
                }
            },
            notatService = object : NotatService {
                override fun opprettNotat(
                    sakId: UUID,
                    referanseId: UUID,
                    referanseType: ReferanseType,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    clock: Clock,
                ): Either<NotatFeil, Notat> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.opprettNotat(sakId, referanseId, referanseType, saksbehandler, clock)
                }

                override fun oppdaterNotatSaksbehandler(
                    sakId: UUID,
                    notatId: UUID,
                    notat: String,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    clock: Clock,
                ): Either<NotatFeil, Notat> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.oppdaterNotatSaksbehandler(sakId, notatId, notat, saksbehandler, clock)
                }

                override fun oppdaterNotatAttestant(
                    sakId: UUID,
                    notatId: UUID,
                    attestantNotat: String,
                    attestant: NavIdentBruker.Attestant,
                    clock: Clock,
                ): Either<NotatFeil, Notat> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.oppdaterNotatAttestant(
                        sakId,
                        notatId,
                        attestantNotat,
                        attestant,
                        clock,
                    )
                }

                override fun leggTilVedlegg(
                    sakId: UUID,
                    notatId: UUID,
                    filnavn: String,
                    mimeType: String,
                    innhold: ByteArray,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    clock: Clock,
                ): Either<NotatFeil, NotatVedlegg> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.leggTilVedlegg(
                        sakId,
                        notatId,
                        filnavn,
                        mimeType,
                        innhold,
                        saksbehandler,
                        clock,
                    )
                }

                override fun slettVedlegg(
                    sakId: UUID,
                    notatId: UUID,
                    vedleggId: UUID,
                    saksbehandler: NavIdentBruker.Saksbehandler,
                    clock: Clock,
                ): Either<NotatFeil, Unit> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.slettVedlegg(sakId, notatId, vedleggId, saksbehandler, clock)
                }

                override fun hentNotaterForSak(sakId: UUID): Either<NotatFeil, List<Notat>> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.hentNotaterForSak(sakId)
                }

                override fun hentNotatMedVedlegg(sakId: UUID, notatId: UUID): Either<NotatFeil, NotatMedVedlegg> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.hentNotatMedVedlegg(sakId, notatId)
                }

                override fun hentNotataForReferanse(
                    sakId: UUID,
                    referanseId: UUID,
                    referanseType: ReferanseType,
                ): Either<NotatFeil, NotatResponse> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.hentNotataForReferanse(sakId, referanseId, referanseType)
                }

                override fun hentNotatMedVedleggForReferanse(
                    sakId: UUID,
                    referanseId: UUID,
                    referanseType: ReferanseType,
                ): Either<NotatFeil, NotatMedVedlegg> {
                    assertHarTilgangTilSak(sakId)
                    return services.notatService.hentNotatMedVedleggForReferanse(sakId, referanseId, referanseType)
                }
            },
            kontrollsamtaleDriftOversiktService = object : KontrollsamtaleDriftOversiktService {
                override fun hentKontrollsamtaleOversikt(toSisteMåneder: Periode): KontrollsamtaleDriftOversikt {
                    return services.kontrollsamtaleDriftOversiktService.hentKontrollsamtaleOversikt(toSisteMåneder)
                }
            },
            reguleringStatusUteståendeService = services.reguleringStatusUteståendeService,
            reguleringRetryService = services.reguleringRetryService,
            regoppslagService = object : RegoppslagServiceInterface {
                override suspend fun hentMottakerAdresse(
                    sakId: UUID,
                    ident: Fnr,
                ): Either<RegoppslagFeil, RegoppslagResponseDTO> {
                    assertHarTilgangTilSak(sakId)
                    return services.regoppslagService.hentMottakerAdresse(sakId, ident)
                }
            },
            reguleringService = services.reguleringService,
            omregningAldersFradragAutomatiskService = services.omregningAldersFradragAutomatiskService,
            sakService = services.sakService,
            kontrollsamtaleNotatService = object : KontrollsamtaleNotatService {
                override fun lagre(
                    sakId: UUID,
                    kontrollsamtaleNotat: KontrollsamtaleNotat,
                ): Either<KontrollsamtaleNotatService.KunneIkkeLagreKontrollnotat, KontrollsamtaleNotat> {
                    assertHarTilgangTilSak(sakId)
                    return services.kontrollsamtaleNotatService.lagre(
                        sakId = sakId,
                        kontrollsamtaleNotat = kontrollsamtaleNotat,
                    )
                }

                override fun hentKontrollsamtaleNotatPdf(
                    sakId: UUID,
                ): Either<KontrollsamtaleNotatService.KunneIkkeLageKontrollnotatPdf, PdfA> {
                    assertHarTilgangTilSak(sakId)
                    return services.kontrollsamtaleNotatService.hentKontrollsamtaleNotatPdf(sakId)
                }

                override fun hentKontrollsamtaleNotat(
                    sakId: UUID,
                ): Either<KontrollsamtaleNotatService.FantIkkeKontrollnotat, KontrollsamtaleNotat> {
                    assertHarTilgangTilSak(sakId)
                    return services.kontrollsamtaleNotatService.hentKontrollsamtaleNotat(sakId)
                }

                override fun opprettJournalpost(
                    sakInfo: SakInfo,
                    kontrollsamtaleNotat: KontrollsamtaleNotat,
                    person: Person,
                ): Either<KontrollsamtaleNotatService.KunneIkkeOppretteJournalpost, JournalpostId> {
                    assertHarTilgangTilSak(sakInfo.sakId)
                    return services.kontrollsamtaleNotatService.opprettJournalpost(
                        sakInfo = sakInfo,
                        kontrollsamtaleNotat = kontrollsamtaleNotat,
                        person = person,
                    )
                }

                override fun forsøkJournalpostPåNytt() {
                    services.kontrollsamtaleNotatService.forsøkJournalpostPåNytt()
                }
            },
            // Ingen person-data involvert (kun tabellnavn og antall rader) - trenger derfor ingen tilgangssjekk.
            supstonadHistoriskService = services.supstonadHistoriskService,
            // HistoriskInfotrygdRevurdering-routene gjør eksplisitt person- og sakstilgangssjekk.
            historiskInfotrygdRevurderingService = services.historiskInfotrygdRevurderingService,
        )
    }

    /**
     * Denne skal kun brukes fra en annen service.
     * Når en service bruker en annen service, vil den ha den ikke-proxyede versjonen.
     * Vi kaster derfor her for å unngå at noen bruker metoden fra feil plass (som ville ha omgått tilgangssjekk).
     */
    private fun kastKanKunKallesFraAnnenService(): Nothing =
        throw IllegalStateException("This should only be called from another service")

    private fun assertHarTilgangTilPerson(fnr: Fnr, sakstype: Sakstype) {
        services.person.sjekkTilgangTilPerson(fnr, sakstype).getOrElse {
            throw Tilgangssjekkfeil(it, fnr)
        }
    }

    private fun assertHarTilgang(personerOgSakstype: PersonerOgSakstype) {
        personerOgSakstype.fnr.forEach { assertHarTilgangTilPerson(it, personerOgSakstype.sakstype) }
    }

    private fun assertHarTilgangTilSak(sakId: UUID) {
        assertHarTilgang(personRepo.hentFnrOgSaktypeForSak(sakId))
    }

    private fun assertHarTilgangTilSøknad(søknadId: UUID) {
        assertHarTilgang(personRepo.hentFnrForSøknad(søknadId))
    }

    private fun assertHarTilgangTilSøknadsbehandling(behandlingId: SøknadsbehandlingId) {
        assertHarTilgang(personRepo.hentFnrForBehandling(behandlingId.value))
    }

    @Suppress("unused")
    private fun assertHarTilgangTilUtbetaling(utbetalingId: UUID30) {
        assertHarTilgang(personRepo.hentFnrForUtbetaling(utbetalingId))
    }

    private fun assertHarTilgangTilRevurdering(revurderingId: RevurderingId) {
        assertHarTilgang(personRepo.hentFnrForRevurdering(revurderingId.value))
    }

    private fun assertHarTilgangTilRegulering(reguleringId: ReguleringId) {
        assertHarTilgang(personRepo.hentFnrForRegulering(reguleringId.value))
    }

    private fun assertHarTilgangTilVedtak(vedtakId: UUID) {
        assertHarTilgang(personRepo.hentFnrForVedtak(vedtakId))
    }

    private fun assertHarTilgangTilKlage(klageId: KlageId) {
        assertHarTilgang(personRepo.hentFnrForKlage(klageId.value))
    }

    private fun assertTilgangTilSakOgHentDokumentPdf(dokumentId: UUID): Either<FantIkkeDokument, DokumentPdf> {
        return services.brev.hentDokumentPdf(dokumentId).fold(
            ifLeft = {
                it.left()
            },
            ifRight = {
                assertHarTilgangTilSak(it.sakId)
                it.right()
            },
        )
    }
}

class Tilgangssjekkfeil(val feil: KunneIkkeHentePerson, val fnr: Fnr) : RuntimeException("Underliggende feil: $feil")

internal class FritekstreferanseIkkePåSak : RuntimeException()
