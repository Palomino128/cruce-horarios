import { Injectable } from '@angular/core';
import { ConstanciaRecuperacion } from '../models';

@Injectable({ providedIn: 'root' })
export class PdfExportService {

  async exportarConstanciaRecuperacion(data: ConstanciaRecuperacion): Promise<void> {
    const [{ jsPDF }, { default: autoTable }] = await Promise.all([
      import('jspdf'),
      import('jspdf-autotable')
    ]);
    const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a4' });
    const pageWidth = doc.internal.pageSize.getWidth();

    // Línea superior institucional UTP (4mm visual -> 2mm rojo #C8102E en hoja blanca)
    doc.setFillColor(200, 16, 46);
    doc.rect(0, 0, pageWidth, 2.5, 'F');

    // Isotipo geométrico [U] [T] [P] sobre fondo blanco puro
    const boxY = 10;
    const boxSize = 8;
    const startX = 14;

    // [U] Rojo UTP (#C8102E)
    doc.setFillColor(200, 16, 46);
    doc.roundedRect(startX, boxY, boxSize, boxSize, 1, 1, 'F');
    // [T] Negro UTP (#111111)
    doc.setFillColor(17, 17, 17);
    doc.roundedRect(startX + boxSize + 1.2, boxY, boxSize, boxSize, 1, 1, 'F');
    // [P] Rojo UTP (#C8102E)
    doc.setFillColor(200, 16, 46);
    doc.roundedRect(startX + (boxSize + 1.2) * 2, boxY, boxSize, boxSize, 1, 1, 'F');

    doc.setTextColor(255, 255, 255);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10);
    doc.text('U', startX + boxSize / 2, boxY + 5.7, { align: 'center' });
    doc.text('T', startX + boxSize + 1.2 + boxSize / 2, boxY + 5.7, { align: 'center' });
    doc.text('P', startX + (boxSize + 1.2) * 2 + boxSize / 2, boxY + 5.7, { align: 'center' });

    // Títulos institucionales en Negro UTP (#111111) y gris neutro (#4B5563)
    const textX = startX + (boxSize + 1.2) * 3 + 4;
    doc.setTextColor(17, 17, 17);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(12);
    doc.text('UNIVERSIDAD TECNOLÓGICA DEL PERÚ (UTP — SEDE AREQUIPA)', textX, 14);

    doc.setTextColor(200, 16, 46);
    doc.setFontSize(10);
    doc.text('CONSTANCIA OFICIAL DE RECUPERACIÓN / REPROGRAMACIÓN DE CLASE', textX, 19.5);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8.5);
    doc.setTextColor(75, 85, 99);
    doc.text('Sistema de Verificación de Cruce de Horarios · Periodo 2026-II', textX, 24.5);

    // Línea divisoria roja institucional (#C8102E)
    doc.setDrawColor(200, 16, 46);
    doc.setLineWidth(0.7);
    doc.line(14, 29, pageWidth - 14, 29);

    // Cabecera de metadatos de la solicitud (fondo claro #F8F9FA con borde #E5E7EB)
    doc.setFillColor(248, 249, 250);
    doc.setDrawColor(229, 231, 235);
    doc.setLineWidth(0.3);
    doc.roundedRect(14, 34, pageWidth - 28, 18, 2, 2, 'FD');

    doc.setTextColor(17, 17, 17);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(10);
    doc.text(`Código de Solicitud: ${data.codigoSolicitud}`, 18, 41);
    doc.setTextColor(6, 95, 70);
    doc.text(`Estado: ${data.estado} / SIN CRUCES`, 18, 48);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9);
    doc.setTextColor(75, 85, 99);
    doc.text(`Fecha de emisión: ${data.fechaEmision}`, pageWidth - 18, 41, { align: 'right' });
    if (data.porcentajeAsistencia != null) {
      doc.setTextColor(6, 95, 70);
      doc.setFont('helvetica', 'bold');
      doc.text(`Asistencia estimada: ${data.porcentajeAsistencia}%`, pageWidth - 18, 48, { align: 'right' });
    }

    const alumnosTexto =
      data.cantidadAlumnos != null && data.aforoSalon != null
        ? `${data.cantidadAlumnos} inscritos / ${data.aforoSalon} aforo máx.`
        : data.cantidadAlumnos != null
          ? `${data.cantidadAlumnos} alumnos inscritos`
          : 'Sin restricción física (Remoto)';

    const aulaTexto = data.ubicacionAula
      ? `${data.aulaAsignada} (${data.ubicacionAula})`
      : data.aulaAsignada;

    const tipoTexto = data.tipoClase
      ? `${data.tipoSalon} (${data.tipoClase})`
      : data.tipoSalon;

    const cursoTexto = `${data.codCurso ? data.codCurso + ' - ' : ''}${data.curso}${data.seccion ? ' (Sección ' + data.seccion + ')' : ''}`;

    const esVirt = (data.aulaAsignada ?? '').trim().toUpperCase().startsWith('AV')
      || (data.aulaAsignada ?? '').trim().toUpperCase() === 'REMOTO'
      || (data.aulaAsignada ?? '').trim().toUpperCase() === 'VIRTUAL'
      || (data.aulaAsignada ?? '').trim().toUpperCase() === 'A0000';
    const entornoAulaTexto = esVirt
      ? `Aula Virtual (${data.aulaAsignada})`
      : `Aula Física (${aulaTexto})`;

    // Tabla estructurada con encabezados claros (#F3F4F6) y texto Negro UTP (#111111)
    autoTable(doc, {
      startY: 58,
      margin: { left: 14, right: 14 },
      head: [['CAMPO ACADÉMICO', 'DETALLE OFICIAL DE LA RECUPERACIÓN']],
      body: [
        ['Docente Titular', `${data.docenteCodigo} — ${data.docenteNombre}`],
        ['Curso Recuperado', cursoTexto],
        ['Tipo de Sesión Recuperada', tipoTexto],
        ['Modalidad', data.modalidad],
        ['Entorno / Aula y Capacidad', `${entornoAulaTexto} · ${alumnosTexto}`],
        ['Nueva Fecha de Recuperación', data.fechaRecuperacion],
        ['Horario de Recuperación', `${data.horaInicio} – ${data.horaFin}`],
        ['Motivo de Reprogramación', data.motivo || 'Recuperación programada'],
        ['Observación de Coordinación', data.observacionCoordinador || 'Aprobado conforme a directiva académica UTP']
      ],
      headStyles: {
        fillColor: [243, 244, 246],
        textColor: [17, 17, 17],
        fontStyle: 'bold',
        fontSize: 9.5,
        lineColor: [200, 16, 46],
        lineWidth: 0.35
      },
      bodyStyles: {
        fontSize: 9.5,
        textColor: [17, 17, 17],
        cellPadding: 4,
        lineColor: [229, 231, 235]
      },
      columnStyles: {
        0: { fontStyle: 'bold', fillColor: [248, 249, 250], cellWidth: 62 }
      },
      theme: 'grid'
    });

    const finalY = (doc as unknown as { lastAutoTable?: { finalY?: number } }).lastAutoTable?.finalY ?? 180;

    // Cuadro de validación oficial (verde semántico suave #ECFDF5 / #065F46)
    doc.setFillColor(236, 253, 245);
    doc.setDrawColor(167, 243, 208);
    doc.roundedRect(14, finalY + 8, pageWidth - 28, 18, 2, 2, 'FD');
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(9);
    doc.setTextColor(6, 95, 70);
    doc.text('VALIDACIÓN AUTOMÁTICA DEL SISTEMA DE CRUCE DE HORARIOS UTP', 18, finalY + 14);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8.5);
    doc.setTextColor(6, 95, 70);
    doc.text(
      'Se verificó disponibilidad de docente, estudiantes matriculados, salón y aforo sin conflictos de horario.',
      18,
      finalY + 21,
      { maxWidth: pageWidth - 36 }
    );

    // Firmas con línea en Negro UTP (#111111)
    const sigY = Math.min(265, finalY + 52);
    doc.setDrawColor(17, 17, 17);
    doc.setLineWidth(0.4);
    doc.line(22, sigY, 90, sigY);
    doc.line(pageWidth - 90, sigY, pageWidth - 22, sigY);

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8.5);
    doc.setTextColor(17, 17, 17);
    doc.text(`Docente Titular (${data.docenteCodigo})`, 56, sigY + 5, { align: 'center' });
    doc.text('Coordinación Académica · UTP', pageWidth - 56, sigY + 5, { align: 'center' });

    const safeCode = data.codigoSolicitud.replace(/[^A-Za-z0-9_-]/g, '');
    doc.save(`Constancia_Recuperacion_${safeCode}.pdf`);
  }
}
