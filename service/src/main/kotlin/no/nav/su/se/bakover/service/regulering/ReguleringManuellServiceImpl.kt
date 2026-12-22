package no.nav.su.se.bakover.service.regulering

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import behandling.regulering.domain.simulering.KunneIkkeSimulereRegulering
import dokument.domain.Dokument
import dokument.domain.brev.BrevService
import no.nav.su.se.bakover.common.domain.PdfA
import no.nav.su.se.bakover.common.domain.oppgave.OppgaveId
import no.nav.su.se.bakover.common.domain.sak.SakInfo
import no.nav.su.se.bakover.common.domain.tid.idagOslo
import no.nav.su.se.bakover.common.ident.NavIdentBruker
import no.nav.su.se.bakover.common.persistence.SessionFactory
import no.nav.su.se.bakover.common.tid.periode.Måned
import no.nav.su.se.bakover.common.tid.periode.Periode
import no.nav.su.se.bakover.domain.brev.command.ReguleringGyldiggjøringBrevCommand
import no.nav.su.se.bakover.domain.oppgave.OppdaterOppgaveInfo
import no.nav.su.se.bakover.domain.oppgave.OppgaveConfig
import no.nav.su.se.bakover.domain.oppgave.OppgaveService
import no.nav.su.se.bakover.domain.regulering.AvsluttetRegulering
import no.nav.su.se.bakover.domain.regulering.IverksattRegulering
import no.nav.su.se.bakover.domain.regulering.KunneIkkeAvslutte
import no.nav.su.se.bakover.domain.regulering.KunneIkkeBehandleRegulering
import no.nav.su.se.bakover.domain.regulering.KunneIkkeHenteReguleringsgrunnlag
import no.nav.su.se.bakover.domain.regulering.KunneIkkeOppretteManuellRegulering
import no.nav.su.se.bakover.domain.regulering.KunneIkkeRegulereManuelt
import no.nav.su.se.bakover.domain.regulering.ManuellReguleringVisning
import no.nav.su.se.bakover.domain.regulering.Regulering
import no.nav.su.se.bakover.domain.regulering.ReguleringId
import no.nav.su.se.bakover.domain.regulering.ReguleringManuellService
import no.nav.su.se.bakover.domain.regulering.ReguleringRepo
import no.nav.su.se.bakover.domain.regulering.ReguleringSomKreverManuellBehandling
import no.nav.su.se.bakover.domain.regulering.ReguleringUnderBehandling
import no.nav.su.se.bakover.domain.regulering.Reguleringstype
import no.nav.su.se.bakover.domain.regulering.Reguleringsvariant
import no.nav.su.se.bakover.domain.regulering.SakTilRegulering
import no.nav.su.se.bakover.domain.regulering.opprettManuellRegulering
import no.nav.su.se.bakover.domain.sak.SakService
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent
import no.nav.su.se.bakover.domain.statistikk.StatistikkEvent.Behandling.ReguleringOmregning
import no.nav.su.se.bakover.oppgave.domain.Oppgavetype
import no.nav.su.se.bakover.service.statistikk.SakStatistikkService
import org.slf4j.LoggerFactory
import person.domain.PersonService
import satser.domain.SatsFactory
import vilkår.inntekt.domain.grunnlag.Fradragsgrunnlag
import vilkår.uføre.domain.Uføregrunnlag
import vilkår.vurderinger.domain.harForventetInntektStørreEnn0
import økonomi.domain.simulering.SimuleringFeilet
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

class ReguleringManuellServiceImpl(
    private val reguleringRepo: ReguleringRepo,
    private val sakService: SakService,
    private val reguleringService: ReguleringServiceImpl,
    private val statistikkService: SakStatistikkService,
    private val satsFactory: SatsFactory,
    private val oppgaveService: OppgaveService,
    private val sessionFactory: SessionFactory,
    private val brevService: BrevService,
    private val personService: PersonService,
    private val clock: Clock,
) : ReguleringManuellService {
    private val log = LoggerFactory.getLogger(this::class.java)

    private fun KunneIkkeSimulereRegulering.tilManuellReguleringsfeil(): KunneIkkeRegulereManuelt =
        when (this) {
            is KunneIkkeSimulereRegulering.SimuleringFeilet -> when (val feil = underliggende) {
                is SimuleringFeilet.Utbetalingskvittering -> KunneIkkeRegulereManuelt.Utbetalingskvittering(feil)
                SimuleringFeilet.UtenforÅpningstid,
                SimuleringFeilet.PersonFinnesIkkeITPS,
                SimuleringFeilet.FinnerIkkeKjøreplanForFraOgMed,
                SimuleringFeilet.OppdragEksistererIkke,
                SimuleringFeilet.FunksjonellFeil,
                SimuleringFeilet.TekniskFeil,
                -> KunneIkkeRegulereManuelt.SimuleringFeilet
            }

            is KunneIkkeSimulereRegulering.Forskjeller,
            KunneIkkeSimulereRegulering.ManglerUføreGrunnlag,
            -> KunneIkkeRegulereManuelt.SimuleringFeilet
        }

    override fun hentRegulering(
        reguleringId: ReguleringId,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeHenteReguleringsgrunnlag, ManuellReguleringVisning> {
        val regulering =
            reguleringRepo.hent(reguleringId) ?: return KunneIkkeHenteReguleringsgrunnlag.FantIkkeRegulering.left()
        val gjeldendeVedtaksdata = sakService.hentGjeldendeVedtaksdata(
            sakId = regulering.sakId,
            periode = regulering.periode,
        ).getOrNull() ?: return KunneIkkeHenteReguleringsgrunnlag.FantIkkeGjeldendeVedtaksdata.left()
        return ManuellReguleringVisning.create(
            gjeldendeVedtaksdata = gjeldendeVedtaksdata,
            regulering = regulering,
        ).right()
    }

    /**
     * Benyttes ikke av reguleringsjobb men av saksbehandler der jobb har vurdert at sak må revurderes unødvendig
     */
    override fun opprettManuellRegulering(
        sakId: UUID,
        begrunnelse: String,
        reguleringsvariant: Reguleringsvariant,
        fraOgMed: Måned?,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeOppretteManuellRegulering, ManuellReguleringVisning> {
        if (reguleringsvariant == Reguleringsvariant.ALDERSFRADRAG && fraOgMed == null) {
            return KunneIkkeOppretteManuellRegulering.ManglerFraOgMed.left()
        }
        val iDag = idagOslo(clock)
        val omregnFraOgMed = when (reguleringsvariant) {
            Reguleringsvariant.GRUNNBELØP -> LocalDate.of(iDag.year, 5, 1)
            Reguleringsvariant.ALDERSFRADRAG -> fraOgMed!!.årOgMåned.atDay(1)
        }
        if (reguleringsvariant == Reguleringsvariant.GRUNNBELØP && iDag.isBefore(omregnFraOgMed)) {
            return KunneIkkeOppretteManuellRegulering.FørMai.left()
        }

        val sak = sakService.hentSak(sakId).getOrElse {
            return KunneIkkeOppretteManuellRegulering.FantIkkeSak.left()
        }

        val sisteTilOgMed = sak.vedtakstidslinje()?.lastOrNull()?.periode?.tilOgMed
            ?: return KunneIkkeOppretteManuellRegulering.UgyldigTilstand("Feil med vedtakslinje").left()
        val gjeldendeVedtaksdata = sak.hentGjeldendeVedtaksdata(
            periode = Periode.create(omregnFraOgMed, sisteTilOgMed),
            clock = clock,
        ).getOrElse {
            return KunneIkkeOppretteManuellRegulering.UgyldigTilstand("Feil med gjeldende vedtaksdata").left()
        }

        val regulering = SakTilRegulering(
            sakInfo = sak.info(),
            gjeldendeVedtaksdata = gjeldendeVedtaksdata,
        ).opprettManuellRegulering(
            saksbehandler = saksbehandler,
            begrunnelse = begrunnelse,
            reguleringsvariant = reguleringsvariant,
            clock = clock,
        )

        reguleringRepo.lagre(regulering)

        return ManuellReguleringVisning(
            gjeldendeVedtaksdata = gjeldendeVedtaksdata.grunnlagsdataOgVilkårsvurderinger,
            regulering = regulering,
        ).right()
    }

    override fun beregnReguleringManuelt(
        reguleringId: ReguleringId,
        uføregrunnlag: List<Uføregrunnlag>,
        fradrag: List<Fradragsgrunnlag>,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.BeregnetRegulering> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeRegulereManuelt.FantIkkeRegulering.left()
        if (regulering !is ReguleringUnderBehandling) return KunneIkkeRegulereManuelt.Beregne.IkkeUnderBehandling.left()
        if (regulering.reguleringstype !is Reguleringstype.MANUELL) return KunneIkkeRegulereManuelt.Beregne.ReguleringstypeAutomatisk.left()
        val sak = sakService.hentSak(regulering.sakId).getOrElse {
            return KunneIkkeRegulereManuelt.FantIkkeSak.left()
        }
        val reguleringNyttGrunnlag = regulering.leggTilBeregningsgrunnlag(
            saksbehandler = saksbehandler,
            fradragsgrunnlag = fradrag,
            uføregrunnlag = uføregrunnlag,
            clock = clock,
        ).getOrElse {
            log.error("Feilet under leggTilBeregningsgrunnlag: ${it.error}")
            return KunneIkkeRegulereManuelt.Beregne.FeilMedBeregningsgrunnlag.left()
        }

        val (simulertRegulering, _) = reguleringService.beregnOgSimulerRegulering(
            reguleringNyttGrunnlag,
            sak.info(),
            sak.utbetalinger,
            satsFactory,
            clock,
        )
            .getOrElse {
                return when (it) {
                    KunneIkkeBehandleRegulering.KunneIkkeBeregne -> KunneIkkeRegulereManuelt.BeregningFeilet.left()
                    is KunneIkkeBehandleRegulering.KunneIkkeSimulere -> it.underliggende.tilManuellReguleringsfeil().left()
                    is KunneIkkeBehandleRegulering.KunneIkkeUtbetale -> KunneIkkeRegulereManuelt.UtbetalingFeilet(it)
                        .left()
                }
            }

        reguleringRepo.lagre(simulertRegulering)
        return simulertRegulering.right()
    }

    override fun forhåndsvisVedtaksbrev(
        reguleringId: ReguleringId,
        attestant: NavIdentBruker.Attestant,
    ): Either<KunneIkkeRegulereManuelt, PdfA> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeRegulereManuelt.FantIkkeRegulering.left()
        if (!regulering.skalSendeVedtaksbrev()) {
            return KunneIkkeRegulereManuelt.KunneIkkeGenerereVedtaksbrev(
                "Reguleringsvariant ${regulering.reguleringsvariant} skal ikke ha vedtaksbrev",
            ).left()
        }
        val sak =
            sakService.hentSakInfo(regulering.sakId).getOrElse { return KunneIkkeRegulereManuelt.FantIkkeSak.left() }

        val attestant = if (regulering is ReguleringUnderBehandling.TilAttestering) {
            attestant
        } else {
            null
        }

        return vedtakPdf(sak, regulering, attestant).map { it.generertDokument }
    }

    override fun reguleringTilAttestering(
        reguleringId: ReguleringId,
        saksbehandler: NavIdentBruker.Saksbehandler,
    ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.TilAttestering> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeRegulereManuelt.FantIkkeRegulering.left()
        val sak =
            sakService.hentSakInfo(regulering.sakId).getOrElse { return KunneIkkeRegulereManuelt.FantIkkeSak.left() }
        if (regulering !is ReguleringUnderBehandling.BeregnetRegulering) return KunneIkkeRegulereManuelt.FeilTilstandForAttestering.left()
        val kode6Vurdering = statistikkService.vurderKode6ForStønadsbehandling(regulering)

        val oppgaveId: OppgaveId = regulering.oppgaveId?.also {
            oppgaveService.hentOppgave(it).getOrElse {
                return KunneIkkeRegulereManuelt.KunneIkkeHenteOppgave.left()
            }
        } ?: oppgaveService.opprettOppgave(
            OppgaveConfig.AttesterRevurdering(
                saksnummer = sak.saksnummer,
                fnr = sak.fnr,
                sakstype = sak.type,
                tilordnetRessurs = null,
                clock = clock,
            ),
        ).getOrElse {
            return KunneIkkeRegulereManuelt.KunneIkkeOppretteOppgave.left()
        }.oppgaveId

        val tilAttestering = regulering.tilAttestering(saksbehandler, oppgaveId)
        sessionFactory.withTransactionContext { tx ->
            reguleringRepo.lagre(tilAttestering, tx)
            when (tilAttestering.reguleringsvariant) {
                Reguleringsvariant.GRUNNBELØP -> statistikkService.lagre(
                    StatistikkEvent.Behandling.Regulering.TilAttestering(
                        tilAttestering,
                    ),
                    kode6Vurdering,
                    tx,
                )

                Reguleringsvariant.ALDERSFRADRAG -> statistikkService.lagre(
                    ReguleringOmregning.TilAttestering(
                        tilAttestering,
                    ),
                    kode6Vurdering,
                    tx,
                )
            }
        }

        return tilAttestering.right()
    }

    override fun godkjennRegulering(
        reguleringId: ReguleringId,
        attestant: NavIdentBruker.Attestant,
    ): Either<KunneIkkeRegulereManuelt, IverksattRegulering> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeRegulereManuelt.FantIkkeRegulering.left()
        if (regulering !is ReguleringUnderBehandling.TilAttestering) return KunneIkkeRegulereManuelt.FeilTilstandForIverksettelse.left()
        if (regulering.saksbehandler.navIdent == attestant.navIdent) return KunneIkkeRegulereManuelt.SaksbehandlerKanIkkeAttestere.left()
        val kode6Vurdering = statistikkService.vurderKode6ForStønadsbehandling(regulering)
        val sak = sakService.hentSak(sakId = regulering.sakId)
            .getOrElse { return KunneIkkeRegulereManuelt.FantIkkeSak.left() }
        val sakinfo = sak.info()
        if (sak.erStanset()) {
            return KunneIkkeRegulereManuelt.StansetYtelseMåStartesFørDenKanReguleres.left()
        }
        val simulering = reguleringService.simulerReguleringOgUtbetaling(
            regulering,
            sakinfo,
            sak.utbetalinger,
            regulering.beregning,
        ).getOrElse {
            return it.tilManuellReguleringsfeil().left()
        }
        val iverksattRegulering = regulering.godkjenn(attestant, clock)

        val vedtakPdf = if (iverksattRegulering.skalSendeVedtaksbrev()) {
            vedtakPdf(sakinfo, regulering, attestant)
        } else {
            null
        }?.getOrElse { return it.left() }

        val vedtak = reguleringService.lagreVedtakOgSendTilUtbetaling(iverksattRegulering, simulering, vedtakPdf)
            .getOrElse { return KunneIkkeRegulereManuelt.UtbetalingFeilet(it).left() }

        when (iverksattRegulering.reguleringsvariant) {
            Reguleringsvariant.GRUNNBELØP -> {
                statistikkService.lagre(
                    hendelse = StatistikkEvent.Behandling.Regulering.Iverksatt(iverksattRegulering, vedtak),
                    vurdering = kode6Vurdering,
                    // kan ikke videreføre transaksjon her da ferdigstillRegulering
                    // utfører kall mot utbetaling så er for sent til å rulle tilbake
                    sessionContext = null,
                )
            }

            Reguleringsvariant.ALDERSFRADRAG -> {
                statistikkService.lagre(
                    hendelse = StatistikkEvent.Behandling.ReguleringOmregning.Iverksatt(iverksattRegulering, vedtak),
                    vurdering = kode6Vurdering,
                    // kan ikke videreføre transaksjon her da ferdigstillRegulering
                    // utfører kall mot utbetaling så er for sent til å rulle tilbake
                    sessionContext = null,
                )
            }
        }

        avsluttOppgave(
            regulering.id,
            regulering.oppgaveId
                ?: throw IllegalStateException("Regulering mangler oppgaveid. ReguleringId: ${regulering.id}"),
            attestant,
        )

        return iverksattRegulering.right()
    }

    override fun underkjennRegulering(
        reguleringId: ReguleringId,
        attestant: NavIdentBruker.Attestant,
        kommentar: String,
    ): Either<KunneIkkeRegulereManuelt, ReguleringUnderBehandling.BeregnetRegulering> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeRegulereManuelt.FantIkkeRegulering.left()
        if (regulering !is ReguleringUnderBehandling.TilAttestering) return KunneIkkeRegulereManuelt.FeilTilstandForUnderkjennelse.left()
        if (regulering.saksbehandler.navIdent == attestant.navIdent) return KunneIkkeRegulereManuelt.SaksbehandlerKanIkkeAttestere.left()
        val kode6Vurdering = statistikkService.vurderKode6ForStønadsbehandling(regulering)
        val underkjentRegulering = regulering.underkjenn(attestant, kommentar, clock)
        sessionFactory.withTransactionContext { tx ->
            reguleringRepo.lagre(underkjentRegulering, tx)
            when (underkjentRegulering.reguleringsvariant) {
                Reguleringsvariant.GRUNNBELØP -> statistikkService.lagre(
                    StatistikkEvent.Behandling.Regulering.Underkjent(
                        underkjentRegulering,
                    ),
                    kode6Vurdering,
                    tx,
                )

                Reguleringsvariant.ALDERSFRADRAG -> statistikkService.lagre(
                    StatistikkEvent.Behandling.ReguleringOmregning.Underkjent(
                        underkjentRegulering,
                    ),
                    kode6Vurdering,
                    tx,
                )
            }
        }

        oppgaveService.oppdaterOppgave(
            regulering.oppgaveId
                ?: throw IllegalStateException("Regulering mangler oppgaveid. ReguleringId: ${regulering.id}"),
            oppdaterOppgaveInfo = OppdaterOppgaveInfo(
                beskrivelse = "Reguleringen er blitt underkjent",
                oppgavetype = Oppgavetype.BEHANDLE_SAK,
                tilordnetRessurs = when (regulering.saksbehandler.erSystembruker()) {
                    true -> OppdaterOppgaveInfo.TilordnetRessurs.Uendret
                    false -> OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(regulering.saksbehandler.navIdent)
                },
            ),
        ).mapLeft {
            log.error("Kunne ikke oppdatere oppgave ${regulering.oppgaveId} for regulering ${regulering.id} med informasjon om at den er underkjent. Feilen var $it")
        }
        return underkjentRegulering.right()
    }

    override fun avslutt(
        reguleringId: ReguleringId,
        avsluttetAv: NavIdentBruker.Saksbehandler,
        begrunnelse: String,
    ): Either<KunneIkkeAvslutte, AvsluttetRegulering> {
        val regulering = reguleringRepo.hent(reguleringId) ?: return KunneIkkeAvslutte.FantIkkeRegulering.left()
        val kode6Vurdering = statistikkService.vurderKode6ForStønadsbehandling(regulering)

        if (regulering is ReguleringUnderBehandling && regulering.oppgaveId != null) {
            avsluttOppgave(
                reguleringId = regulering.id,
                oppgaveId = regulering.oppgaveId!!,
                saksbehandler = avsluttetAv,
            )
        }
        return when (regulering) {
            is ReguleringUnderBehandling -> {
                val avsluttetRegulering = regulering.avslutt(
                    avsluttetAv,
                    begrunnelse,
                    clock = clock,
                )
                sessionFactory.withTransactionContext { tx ->
                    reguleringRepo.lagre(avsluttetRegulering, tx)

                    when (avsluttetRegulering.reguleringsvariant) {
                        Reguleringsvariant.GRUNNBELØP -> statistikkService.lagre(
                            StatistikkEvent.Behandling.Regulering.Avsluttet(
                                avsluttetRegulering,
                                avsluttetAv,
                            ),
                            kode6Vurdering,
                            tx,
                        )

                        Reguleringsvariant.ALDERSFRADRAG -> statistikkService.lagre(
                            StatistikkEvent.Behandling.ReguleringOmregning.Avsluttet(
                                avsluttetRegulering,
                                avsluttetAv,
                            ),
                            kode6Vurdering,
                            tx,
                        )
                    }
                }
                avsluttetRegulering.right()
            }

            else -> KunneIkkeAvslutte.UgyldigTilstand.left()
        }
    }

    override fun hentStatusForÅpneManuelleReguleringer(): List<ReguleringSomKreverManuellBehandling> {
        return reguleringRepo.hentStatusForÅpneManuelleReguleringer()
    }

    private fun avsluttOppgave(
        reguleringId: ReguleringId,
        oppgaveId: OppgaveId,
        saksbehandler: NavIdentBruker,
    ) {
        oppgaveService.lukkOppgave(
            oppgaveId = oppgaveId,
            tilordnetRessurs = OppdaterOppgaveInfo.TilordnetRessurs.NavIdent(saksbehandler.navIdent),
        ).onLeft {
            if (it.feilPgaAlleredeFerdigstilt()) {
                log.warn("Oppgave $oppgaveId er allerede ferdigstilt for regulering=$reguleringId")
            } else {
                log.error("Kunne ikke lukke oppgave $oppgaveId ved avslutting av regulering=$reguleringId. Dette må gjøres manuelt.")
            }
        }.onRight {
            log.info("Lukket oppgave $oppgaveId ved avslutting av regulering $reguleringId")
        }
    }

    private fun vedtakPdf(
        sak: SakInfo,
        regulering: Regulering,
        attestant: NavIdentBruker.Attestant?,
    ): Either<KunneIkkeRegulereManuelt, Dokument.UtenMetadata.Vedtak> {
        val manglerAdresse = personService.hentPerson(sak.fnr, sak.type).getOrElse {
            return KunneIkkeRegulereManuelt.FantIkkeAdresseTilBruker("Fant ikke bruker i PDL").left()
        }.adresse.isNullOrEmpty()
        if (manglerAdresse) {
            return KunneIkkeRegulereManuelt.FantIkkeAdresseTilBruker("Bruker mangler adresse i PDL")
                .left()
        }

        val beregning = regulering.beregning
            ?: return KunneIkkeRegulereManuelt.KunneIkkeGenerereVedtaksbrev("Mangler beregning").left()
        val dokumentCommand = ReguleringGyldiggjøringBrevCommand(
            fødselsnummer = sak.fnr,
            saksnummer = sak.saksnummer,
            sakstype = sak.type,
            fraOgMed = regulering.periode.fraOgMed,
            saksbehandler = regulering.saksbehandler,
            beregning = beregning,
            forventetInntektStørreEnn0 = regulering.vilkårsvurderinger.uføreVilkår()
                .fold(
                    ifLeft = { false },
                    ifRight = { it.grunnlag.harForventetInntektStørreEnn0() },
                ),
            bosituasjon = regulering.grunnlagsdata.bosituasjon,
            attestant = attestant,
        )
        return brevService.lagDokumentPdf(dokumentCommand).fold(
            ifLeft = {
                KunneIkkeRegulereManuelt.KunneIkkeGenerereVedtaksbrev("Feilet under generering av vedtaksbrev")
                    .left()
            },
            ifRight = { brev ->
                (brev as? Dokument.UtenMetadata.Vedtak)?.right()
                    ?: throw IllegalStateException("Dokumenttype er noe annet enn vedtak for regulering")
            },
        )
    }
}
