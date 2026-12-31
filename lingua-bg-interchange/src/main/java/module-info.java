module eu.ideya.lingua.bg.interchange {
	requires java.xml;
	requires org.slf4j;
	requires rdf4j.model;
	requires rdf4j.model.api;
	requires rdf4j.rio.api;
	requires rdf4j.rio.turtle;
	requires rdf4j.rio.ntriples;
	requires rdf4j.rio.nquads;

	requires com.ctc.wstx;
	requires com.google.gson;
	requires org.apache.commons.cli;
	requires org.apache.commons.compress;
	requires org.tukaani.xz;

	exports eu.ideya.lingua.bg.interchange;
}
