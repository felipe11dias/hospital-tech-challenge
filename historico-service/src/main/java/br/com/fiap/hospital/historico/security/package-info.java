/**
 * Resource server que verifica o token só com a chave pública (F1 FR-011; research R3, R12). As
 * respostas 401 e 403 e o conversor de roles são cópias das do agendamento, de propósito: nenhum
 * módulo compartilhado entre serviços (constituição, Princípio IV).
 */
package br.com.fiap.hospital.historico.security;
