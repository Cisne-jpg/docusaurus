import type {ReactNode} from 'react';
import clsx from 'clsx';
import Link from '@docusaurus/Link';
import useDocusaurusContext from '@docusaurus/useDocusaurusContext';
import Layout from '@theme/Layout';
import Heading from '@theme/Heading';

import styles from './index.module.css';

const architecturePages = [
  {
    title: 'Resumen ejecutivo',
    description: 'Indice general, alcance, diagrama global y fuentes analizadas.',
    to: '/docs/architecture',
  },
  {
    title: '01. System Context',
    description: 'Objetivo, actores, sistemas externos, alcance y diagrama C1.',
    to: '/docs/architecture/system-context',
  },
  {
    title: '02. Container View',
    description: 'Contenedores, relaciones, despliegue simplificado y capacidad.',
    to: '/docs/architecture/container',
  },
  {
    title: '03. Component View',
    description: 'Componentes internos, flujo por canal y observaciones de diseno.',
    to: '/docs/architecture/component',
  },
  {
    title: '04. Code View',
    description: 'Vista de codigo, clases, secuencias y mapeo hacia capas.',
    to: '/docs/architecture/code',
  },
  {
    title: '05. Runtime y Deployment',
    description: 'Runtime multicanal, flujos principales, Docker y observabilidad.',
    to: '/docs/architecture/runtime-deployment',
  },
  {
    title: '06. Decisiones, Riesgos y Evolucion',
    description: 'Decisiones arquitectonicas, riesgos, deuda tecnica y roadmap.',
    to: '/docs/architecture/decisions-risks',
  },
];

function HomepageHeader() {
  const {siteConfig} = useDocusaurusContext();
  return (
    <header className={clsx('hero hero--primary', styles.heroBanner)}>
      <div className="container">
        <Heading as="h1" className="hero__title">
          Arquitectura C4
        </Heading>
        <p className="hero__subtitle">
          Telegram Agent UI Phase 3
        </p>
        <div className={styles.buttons}>
          <Link
            className="button button--secondary button--lg"
            to="/docs/architecture">
            Abrir resumen
          </Link>
        </div>
      </div>
    </header>
  );
}

function ArchitectureIndex() {
  return (
    <section className={styles.indexSection}>
      <div className="container">
        <div className={styles.sectionHeader}>
          <Heading as="h2">Indice de documentacion</Heading>
          <p>
            Estas son las paginas Markdown disponibles en <code>src/pages</code>.
          </p>
        </div>
        <div className={styles.pageGrid}>
          {architecturePages.map((page) => (
            <Link className={styles.pageCard} to={page.to} key={page.to}>
              <Heading as="h3">{page.title}</Heading>
              <p>{page.description}</p>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}

export default function Home(): ReactNode {
  const {siteConfig} = useDocusaurusContext();
  return (
    <Layout
      title={`Arquitectura C4 | ${siteConfig.title}`}
      description="Indice de documentacion de arquitectura C4 para Telegram Agent UI Phase 3">
      <HomepageHeader />
      <main>
        <ArchitectureIndex />
      </main>
    </Layout>
  );
}
